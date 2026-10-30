# Natural workplace English update

The English conversion stage now rewrites intended meaning into fluent conversational English instead of preserving the source language's word order. Clean English aims for a natural message to a colleague; Professional English adds a polished workplace tone.

The update explicitly preserves whether a sentence is a question, request or statement, as well as speaker perspective, negation, tense and the order of events. It removes accidental repetition and unfinished restarts. For example, a question about what task to do after the current one should remain a question, rather than becoming an instruction to start arbitrary work.

Representative intended output: **“What should I work on after I finish this task?”**

The speech stage also receives a fidelity prompt to preserve question wording and mixed-language speech. A rewrite cannot reliably recover meaning that was absent or incorrect in the speech transcript. Compare the source transcript if a new recording still has the wrong intent.

Validation: existing 27 backend handler/contract tests pass, including translation routing in all styles and the request's question-preservation guidance. These are not live translation-quality evaluations. A fresh real recording is still needed to assess the reported phrase.
