#!/usr/bin/env python3
"""Verify GGUF Q8_0 conversion against Friday's native row layout.

With --source/--assembler/--linker/--qemu, this extracts the exact pinned
gg_q8_rows routine from upstream gguf.s, assembles it unchanged, executes it
under AArch64 QEMU, and compares every output byte and dequantized value.
"""
import argparse
import struct
import subprocess
import tempfile
import unittest
from pathlib import Path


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


def run_actual_gg_q8_rows(source: Path, assembler: str, linker: str, qemu: str,
                          blocks: int, rows: int):
    text = source.read_text(encoding="utf-8")
    start = text.find("gg_q8_rows:")
    end = text.find(".size gg_q8_rows", start)
    if start < 0 or end < 0:
        raise AssertionError("pinned gguf.s does not contain a complete gg_q8_rows routine")
    routine = text[start:end]
    k = blocks * 32
    source_rows = []
    for row in range(rows):
        packed = bytearray()
        for block in range(blocks):
            scale = 0.015625 * (1 + row * blocks + block)
            quantized = [((i * 7 + block * 11 + row * 13) % 255) - 127 for i in range(32)]
            packed.extend(struct.pack("<e32b", scale, *quantized))
        source_rows.append(bytes(packed))
    input_bytes = b"".join(source_rows)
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
        subprocess.run([assembler, "-o", str(obj), str(asm)], check=True, capture_output=True, text=True)
        subprocess.run([linker, "-static", "-o", str(binary), str(obj)], check=True, capture_output=True, text=True)
        result = subprocess.run([qemu, str(binary)], check=True, capture_output=True, timeout=20)
        if len(result.stdout) != output_size:
            raise AssertionError(f"gg_q8_rows emitted {len(result.stdout)} bytes, expected {output_size}")
        return input_bytes, result.stdout, source_rows


class Q8LayoutRegressionTest(unittest.TestCase):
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

    def test_actual_pinned_assembly_gg_q8_rows_matches_gguf_dequantization(self):
        if not ACTUAL:
            self.skipTest("actual AArch64 converter harness not configured")
        source, assembler, linker, qemu = ACTUAL
        for blocks in (1, 2, 7):
            with self.subTest(tensor=f"actual.gg_q8_rows.{blocks}_blocks"):
                gguf, engine, rows_data = run_actual_gg_q8_rows(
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


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path)
    parser.add_argument("--assembler")
    parser.add_argument("--linker")
    parser.add_argument("--qemu")
    args = parser.parse_args()
    supplied = [args.source, args.assembler, args.linker, args.qemu]
    if any(supplied) and not all(supplied):
        parser.error("--source, --assembler, --linker and --qemu must be supplied together")
    if all(supplied):
        ACTUAL = (args.source, args.assembler, args.linker, args.qemu)
    unittest.main(argv=["test_q8_layout.py"], verbosity=2)
