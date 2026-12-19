#!/usr/bin/env python3
"""Verify GGUF Q8_0 conversion against Friday's native row layout.

With --source/--assembler/--linker/--qemu, this extracts the exact pinned
gg_q8_rows routine from upstream gguf.s, assembles it unchanged, executes it
under AArch64 QEMU, and compares every output byte and dequantized value.
"""
import argparse
import struct
import subprocess
import sys
import tempfile
import unittest
from types import SimpleNamespace
from unittest.mock import patch
from pathlib import Path
from unittest.mock import patch


def run_checked(command, **kwargs):
    """Run a tool while preserving its captured diagnostics on failure."""
    kwargs.setdefault("capture_output", True)
    kwargs.setdefault("text", True)
    try:
        return subprocess.run(command, check=True, **kwargs)
    except subprocess.CalledProcessError as error:
        rendered = " ".join(str(part) for part in error.cmd)
        raise AssertionError(
            f"Command failed with exit {error.returncode}: {rendered}\\n"
            f"stdout:\\n{error.stdout or ''}\\n"
            f"stderr:\\n{error.stderr or ''}"
        ) from error


def gg_q8_rows_reference(gguf_row: bytes, blocks: int) -> bytes:
    """Reference layout: all int8 values first, then all fp16 scales."""
    if len(gguf_row) != blocks * 34:
        raise ValueError("Q8_0 row must contain exactly 34 bytes per block")
    values = bytearray()
    scales = bytearray()
    for block in range(blocks):
        start = block * 34
        scales.extend(gguf_row[start:start + 2])
        values.extend(gguf_row[start + 2:start + 34])
    return bytes(values + scales)


def dequant_gguf(row: bytes, blocks: int):
    values = []
    for block in range(blocks):
        start = block * 34
        scale = struct.unpack_from("<e", row, start)[0]
        values.extend(scale * value for value in struct.unpack_from("<32b", row, start + 2))
    return values


def dequant_engine(row: bytes, blocks: int):
    values = []
    value_bytes = blocks * 32
    for block in range(blocks):
        scale = struct.unpack_from("<e", row, value_bytes + block * 2)[0]
        values.extend(scale * value for value in struct.unpack_from("<32b", row, block * 32))
    return values


def run_checked_command(command, operation: str):
    """Run a tool while preserving diagnostics when its exit status is non-zero."""
    result = subprocess.run(
        command, check=False, capture_output=True, text=True
    )
    if result.returncode != 0:
        raise AssertionError(
            f"{operation} failed with exit code {result.returncode}. "
            f"Command: {command!r}\\n"
            f"stdout:\\n{result.stdout}\\n"
            f"stderr:\\n{result.stderr}"
        )
    return result


def run_actual_gg_q8_rows(source: Path, assembler: str, linker: str, qemu: str,
                          blocks: int, rows: int, input_bytes=None):
    text = source.read_text(encoding="utf-8")
    start = text.find("gg_q8_rows:")
    end = text.find(".size gg_q8_rows", start)
    if start < 0 or end < 0:
        raise AssertionError("pinned gguf.s does not contain a complete gg_q8_rows routine")
    routine = text[start:end]
    k = blocks * 32
    if input_bytes is None:
        source_rows = []
        for row in range(rows):
            packed = bytearray()
            for block in range(blocks):
                scale = 0.015625 * (1 + row * blocks + block)
                quantized = [((i * 7 + block * 11 + row * 13) % 255) - 127 for i in range(32)]
                packed.extend(struct.pack("<e32b", scale, *quantized))
            source_rows.append(bytes(packed))
        input_bytes = b"".join(source_rows)
    if len(input_bytes) != rows * blocks * 34:
        raise ValueError("actual Q8_0 input bytes do not match row/block geometry")
    output_size = rows * blocks * 34

    def byte_directives(data):
        return "\n".join(
            "    .byte " + ", ".join(f"0x{x:02x}" for x in data[i:i + 16])
            for i in range(0, len(data), 16)
        )

    harness = f""".arch armv8-a
.text
.global _start
.global gg_q8_rows
_start:
    adr x0, q8_input
    adr x1, q8_output
    mov x2, #{rows}
    mov x3, #{k}
    bl gg_q8_rows
    mov x0, #1
    adr x1, q8_output
    mov x2, #{output_size}
    mov x8, #64
    svc #0
    mov x0, #0
    mov x8, #93
    svc #0

{routine}

.data
.balign 16
q8_input:
{byte_directives(input_bytes)}
.bss
.balign 16
q8_output:
    .skip {output_size}
"""
    with tempfile.TemporaryDirectory(prefix="friday-q8-asm-") as temp:
        root = Path(temp)
        asm = root / "q8_test.s"
        obj = root / "q8_test.o"
        binary = root / "q8_test"
        asm.write_text(harness, encoding="utf-8")
        run_checked([assembler, "-o", str(obj), str(asm)])
        run_checked([linker, "-static", "-o", str(binary), str(obj)])
        result = run_checked([qemu, str(binary)], timeout=20, text=False)
        if len(result.stdout) != output_size:
            raise AssertionError(f"gg_q8_rows emitted {len(result.stdout)} bytes, expected {output_size}")
        return input_bytes, result.stdout


class Q8LayoutRegressionTest(unittest.TestCase):
    def test_assembler_failure_preserves_stderr_for_diagnosis(self):
        failure = SimpleNamespace(
            returncode=1,
            stdout="assembler stdout",
            stderr="unsupported instruction in Q8 harness",
        )
        with patch.object(subprocess, "run", return_value=failure):
            with self.assertRaisesRegex(
                AssertionError, "unsupported instruction in Q8 harness"
            ):
                run_checked_command(
                    ["aarch64-linux-gnu-as", "q8_test.s"],
                    "assemble Q8 harness",
                )

    def test_failed_tool_command_preserves_stderr(self):
        failure = subprocess.CalledProcessError(
            1, ["aarch64-linux-gnu-as", "q8_test.s"],
            output="assembler output", stderr="q8_test.s:17: Error: bad instruction"
        )
        with patch("subprocess.run", side_effect=failure):
            with self.assertRaisesRegex(AssertionError, "bad instruction"):
                run_checked(["aarch64-linux-gnu-as", "q8_test.s"])

    def test_dequantizers_expand_each_signed_quantized_value(self):
        gguf = struct.pack("<e32b", 0.125, *range(-16, 16))
        engine = gg_q8_rows_reference(gguf, 1)
        expected = [0.125 * value for value in range(-16, 16)]
        self.assertEqual(dequant_gguf(gguf, 1), expected)
        self.assertEqual(dequant_engine(engine, 1), expected)
        self.assertTrue(all(isinstance(value, float) for value in dequant_engine(engine, 1)))
        print("PASS tensor=synthetic.q8_dequantizer scalar_expansion=exact")

    def test_reference_layout_preserves_dequantized_gguf_values(self):
        for block_count in (1, 2, 7):
            with self.subTest(tensor=f"synthetic.q8_{block_count}_blocks"):
                blocks = []
                for b in range(block_count):
                    scale = 0.03125 * (b + 1)
                    quantized = tuple(((i * 7 + b * 11) % 255) - 127 for i in range(32))
                    blocks.append(struct.pack("<e32b", scale, *quantized))
                gguf = b"".join(blocks)
                engine = gg_q8_rows_reference(gguf, block_count)
                self.assertEqual(len(engine), len(gguf))
                self.assertEqual(dequant_engine(engine, block_count), dequant_gguf(gguf, block_count))
                print(f"PASS tensor=synthetic.q8_{block_count}_blocks converter=layout_reference dequant=exact")

    def test_raw_gguf_bytes_are_not_engine_layout_and_mapping_is_rejected(self):
        scale = 0.125
        quantized = tuple(range(-16, 16))
        gguf = struct.pack("<e32b", scale, *quantized)
        engine = gg_q8_rows_reference(gguf, 1)
        self.assertNotEqual(gguf, engine)
        patch = (
            Path(__file__).resolve().parents[1]
            / "patches/llm.asm/0001-demand-page-direct-matrices.patch"
        ).read_text(encoding="utf-8")
        self.assertIn("SAFETY HOLD: raw GGUF Q8_0 bytes are not the engine's gg_q8_rows layout", patch)
        self.assertIn("+        ldr     x16, [x9, #ME_FMT]", patch)
        self.assertIn("+        cmp     x16, #1", patch)
        self.assertIn("+        b.eq    .Lml_plan_anon", patch)
        self.assertIn("+        cmp     x16, #0", patch)
        self.assertIn("+        b.ne    .Lml_plan_anon", patch)
        self.assertIn("+        cmp     x3, #MF_ASMBIN", patch)
        self.assertIn("+        mov     x2, #PROT_READ", patch)
        self.assertIn("+        mov     x3, #MAP_PRIVATE", patch)
        print("PASS tensor=synthetic.q8_layout raw_gguf_mapping=REJECTED")

    def test_actual_model_q8_tensors_match_native_rows_and_dequantization(self):
        if not MODEL:
            self.skipTest("actual pinned Qwen3 GGUF model not configured")
        if not ACTUAL:
            self.skipTest("actual AArch64 converter harness not configured")

        import numpy as np

        sys.path.insert(0, str(CONVERTER.parent))
        import gguf_to_asmbin as native_converter

        model = native_converter.GGUF(str(MODEL))
        by_row_width = {}
        tensor_count = 0
        for name, (dims, tensor_type, offset) in model.tensors.items():
            if tensor_type != native_converter.T_Q8_0 or len(dims) != 2:
                continue
            k, rows = dims
            if k % 32 or rows <= 0:
                self.fail(f"{name}: invalid Q8_0 matrix geometry dims={dims}")
            row_bytes = (k // 32) * 34
            for row in sorted({0, rows - 1}):
                start = model.data + offset + row * row_bytes
                raw = bytes(model.m[start:start + row_bytes])
                by_row_width.setdefault(k, []).append((name, rows, row, raw))
            tensor_count += 1

        self.assertGreater(tensor_count, 0, "the pinned model contains no Q8_0 matrices")
        passed = 0
        for k, samples in sorted(by_row_width.items()):
            blocks = k // 32
            input_bytes = b"".join(sample[3] for sample in samples)
            _, actual_rows = run_actual_gg_q8_rows(
                *ACTUAL, blocks=blocks, rows=len(samples), input_bytes=input_bytes
            )
            row_bytes = blocks * 34
            reordered_by_tensor = {}
            for index, (name, total_rows, row, raw) in enumerate(samples):
                start = index * row_bytes
                actual = actual_rows[start:start + row_bytes]
                expected = native_converter.rows_for(
                    model, name, total_rows, k, row, row + 1
                )[0].tobytes()
                self.assertEqual(actual, expected, f"{name}[{row}] native bytes differ")
                reordered_by_tensor[name] = reordered_by_tensor.get(name, False) or raw != actual
                engine_values = native_converter.dequant(
                    np.frombuffer(actual, dtype=np.uint8).reshape(1, -1), 0, k
                )
                gguf_values = native_converter.file_weights(
                    model, name, total_rows, k, row, row + 1
                )
                np.testing.assert_array_equal(engine_values, gguf_values)
                passed += 1
                print(
                    f"PASS tensor={name} row={row} q8_rows=exact "
                    "dequant=exact"
                )
            for tensor_name in sorted(reordered_by_tensor):
                self.assertTrue(
                    reordered_by_tensor[tensor_name],
                    f"{tensor_name}: raw GGUF and native row layouts unexpectedly match"
                )
                print(f"PASS tensor={tensor_name} raw_gguf_mapping=REJECTED")
        print(f"PASS q8_model_tensors={tensor_count} sampled_rows={passed} per_tensor=PASS")

    def test_actual_pinned_assembly_gg_q8_rows_matches_gguf_dequantization(self):
        if not ACTUAL:
            self.skipTest("actual AArch64 converter harness not configured")
        source, assembler, linker, qemu = ACTUAL
        for blocks in (1, 2, 7):
            with self.subTest(tensor=f"actual.gg_q8_rows.{blocks}_blocks"):
                gguf, engine = run_actual_gg_q8_rows(
                    source, assembler, linker, qemu, blocks, rows=2
                )
                row_bytes = blocks * 34
                self.assertEqual(len(engine), len(gguf))
                for row in range(2):
                    src_row = gguf[row * row_bytes:(row + 1) * row_bytes]
                    dst_row = engine[row * row_bytes:(row + 1) * row_bytes]
                    expected = gg_q8_rows_reference(src_row, blocks)
                    self.assertEqual(dst_row, expected)
                    self.assertEqual(
                        dequant_engine(dst_row, blocks),
                        dequant_gguf(src_row, blocks),
                    )
                print(
                    f"PASS tensor=actual.gg_q8_rows.{blocks}_blocks rows=2 "
                    "dequant=exact bytes=exact"
                )


ACTUAL = None
MODEL = None
CONVERTER = None


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path)
    parser.add_argument("--assembler")
    parser.add_argument("--linker")
    parser.add_argument("--qemu")
    parser.add_argument("--model", type=Path)
    parser.add_argument("--converter", type=Path)
    args = parser.parse_args()
    supplied = [args.source, args.assembler, args.linker, args.qemu]
    if any(supplied) and not all(supplied):
        parser.error("--source, --assembler, --linker and --qemu must be supplied together")
    if all(supplied):
        ACTUAL = (args.source, args.assembler, args.linker, args.qemu)
    if bool(args.model) != bool(args.converter):
        parser.error("--model and --converter must be supplied together")
    if args.model:
        MODEL = args.model
        CONVERTER = args.converter
    unittest.main(argv=["test_q8_layout.py"], verbosity=2)
