#!/usr/bin/env python3
"""Build the Android ONNX Runtime Extensions tokenizer graph."""

import sys
from pathlib import Path

import onnx
from onnx import TensorProto, helper
from onnxruntime_extensions.tools.pre_post_processing import (
    PrePostProcessor,
    create_named_value,
)
from onnxruntime_extensions.tools.pre_post_processing.steps.nlp import (
    SentencePieceTokenizer,
    TokenizerParam,
)


def main() -> int:
    if len(sys.argv) != 3:
        raise SystemExit("usage: build-embeddinggemma-tokenizer.py TOKENIZER_MODEL OUTPUT")
    tokenizer_model = Path(sys.argv[1]).resolve(strict=True)
    output = Path(sys.argv[2]).resolve()
    model_inputs = [
        helper.make_tensor_value_info(
            "input_ids",
            TensorProto.INT64,
            [1, "sequence_length"],
        ),
        helper.make_tensor_value_info(
            "attention_mask",
            TensorProto.INT64,
            [1, "sequence_length"],
        ),
    ]
    model_outputs = [
        helper.make_tensor_value_info(
            "token_ids",
            TensorProto.INT64,
            [1, "sequence_length"],
        ),
        helper.make_tensor_value_info(
            "mask",
            TensorProto.INT64,
            [1, "sequence_length"],
        ),
    ]
    graph = helper.make_graph(
        [
            helper.make_node("Identity", ["input_ids"], ["token_ids"]),
            helper.make_node("Identity", ["attention_mask"], ["mask"]),
        ],
        "embeddinggemma_tokenizer",
        model_inputs,
        model_outputs,
    )
    passthrough = helper.make_model(
        graph,
        opset_imports=[helper.make_opsetid("", 21)],
    )
    pipeline = PrePostProcessor(
        [create_named_value("input_text", TensorProto.STRING, [1])],
        21,
    )
    pipeline.add_pre_processing(
        [
            SentencePieceTokenizer(
                TokenizerParam(tokenizer_model, tweaked_bos_id=2),
                add_bos=True,
                add_eos=True,
            ),
        ],
    )
    output.parent.mkdir(parents=True, exist_ok=True)
    onnx.save(pipeline.run(passthrough), output)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
