#!/usr/bin/env python3
"""Compare Friday's first-token logits with a pinned llama.cpp mmap reference.

CI runs this against both the deterministic synthetic Qwen3 fixture and the
pinned real Qwen3 0.6B Q8_0 artifact. Both runtimes receive identical token IDs
from one fixed chat prompt, tokenized by the worker.
The acceptance metric is max absolute logit error / reference logit spread;
top-1 must also agree whenever the reference has a clear lead.
"""
import argparse
import subprocess
import sys
from pathlib import Path

import numpy as np

PROMPT = "<|im_start|>user\nHello Friday.<|im_end|>\n<|im_start|>assistant\n"
TOLERANCE = 0.05


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--gguf", type=Path, required=True)
    parser.add_argument("--worker", type=Path, required=True)
    parser.add_argument("--llama-reference", type=Path, required=True)
    parser.add_argument("--eval-quant", type=Path, required=True)
    parser.add_argument("--label", default="fixture.qwen3")
    args = parser.parse_args()

    sys.path.insert(0, str(args.eval_quant.parent))
    import eval_quant
    # The worker is AArch64 while the CI reference executable runs on x86_64.
    eval_quant.RUN_PREFIX = ["qemu-aarch64", "-cpu", "max"]
    # Tokenize one fixed chat prompt with the worker, then give identical token
    # IDs to both runtimes. This avoids hiding a tokenizer mismatch in logits.
    tokens = eval_quant.tokenize(str(args.worker), str(args.gguf), PROMPT)
    if not tokens:
        raise AssertionError("worker tokenizer returned an empty fixed prompt")

    reference_run = subprocess.run(
        [str(args.llama_reference), str(args.gguf), ",".join(map(str, tokens))],
        check=True, capture_output=True,
    )
    reference = np.frombuffer(reference_run.stdout, dtype="<f4").copy()
    if reference.size != 151936:
        raise AssertionError(
            f"llama.cpp emitted {reference.size} logits; expected fixture vocabulary 151936"
        )

    worker = eval_quant.asm_logits(
        str(args.worker), str(args.gguf), tokens, 2, int(reference.size)
    )[-1]
    if worker.shape != reference.shape:
        raise AssertionError(f"worker logits shape {worker.shape} != llama.cpp {reference.shape}")
    if not np.isfinite(reference).all() or not np.isfinite(worker).all():
        raise AssertionError("first-token logits contain NaN or infinity")

    spread = float(reference.max() - reference.min())
    if not np.isfinite(spread) or spread <= 0.0:
        raise AssertionError(f"llama.cpp reference logit spread is invalid: {spread}")
    max_abs = float(np.max(np.abs(worker - reference)))
    relative = max_abs / spread
    reference_top = int(reference.argmax())
    worker_top = int(worker.argmax())
    ordered = np.partition(reference, -2)
    clear_lead = float(ordered[-1] - ordered[-2]) > 2.0 * max_abs

    print(
        f"tensor={args.label}.first_token_logits "
        f"llama_cpp_top1={reference_top} worker_top1={worker_top} "
        f"max_abs={max_abs:.9g} spread={spread:.9g} "
        f"relative_spread_error={relative:.9g} tolerance={TOLERANCE:.3f} "
        f"clear_lead={str(clear_lead).lower()}"
    )
    if relative > TOLERANCE:
        raise AssertionError(
            f"first-token logits exceed stated tolerance: {relative:.6g} > {TOLERANCE}"
        )
    if clear_lead and reference_top != worker_top:
        raise AssertionError(
            f"first-token top-1 differs despite clear reference lead: "
            f"llama.cpp={reference_top}, worker={worker_top}"
        )
    print(f"PASS tensor={args.label}.first_token_logits reference=llama.cpp")


if __name__ == "__main__":
    main()
