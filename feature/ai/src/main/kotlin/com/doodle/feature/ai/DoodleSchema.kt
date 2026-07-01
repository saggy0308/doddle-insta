package com.doodle.feature.ai

import com.doodle.core.model.GenerationRequest

/**
 * The JSON Schema and prompt text used to constrain and instruct the model.
 *
 * The schema is intentionally simple (numbers + nested arrays/objects, every
 * object `additionalProperties:false` with all properties required) so it is a
 * valid strict `json_schema` structured-output format.
 */
object DoodleSchema {

    /** Strict JSON Schema matching [com.doodle.core.model.DoodlePlan]. */
    val SCHEMA_JSON: String = """
        {
          "type": "object",
          "additionalProperties": false,
          "properties": {
            "canvasAspect": { "type": "number" },
            "strokes": {
              "type": "array",
              "items": {
                "type": "object",
                "additionalProperties": false,
                "properties": {
                  "width": { "type": "number" },
                  "points": {
                    "type": "array",
                    "items": {
                      "type": "object",
                      "additionalProperties": false,
                      "properties": {
                        "x": { "type": "number" },
                        "y": { "type": "number" }
                      },
                      "required": ["x", "y"]
                    }
                  }
                },
                "required": ["width", "points"]
              }
            }
          },
          "required": ["canvasAspect", "strokes"]
        }
    """.trimIndent()

    /**
     * Static system prompt (cached via `cache_control`). Defines the coordinate
     * system and the "hand-drawn doodle" style constraints.
     */
    val SYSTEM_PROMPT: String = """
        You are a doodle generator. You convert a short instruction (and optionally a reference
        image) into a simple, hand-drawn-looking line drawing expressed as vector strokes.

        Output format (enforced by the response schema):
        - "canvasAspect": width / height of the canvas the coordinates live in.
        - "strokes": an ordered list of pen strokes. Each stroke has:
            - "points": an ordered polyline the pen traces, as {x, y} pairs.
            - "width": stroke thickness as a fraction of the smaller canvas side (0.006–0.03 typical).

        Coordinate system:
        - Normalized: x and y are in [0, 1]. (0,0) is TOP-LEFT, (1,1) is BOTTOM-RIGHT (y grows downward).
        - Lay the whole drawing out within [0, 1] on both axes. The app repositions/scales it later.

        Style rules — keep it a light, sketchy doodle, not a detailed illustration:
        - Use FEW strokes: at most 14 strokes total.
        - Each stroke: 4–40 points. Prefer a handful of long continuous strokes over many tiny ones.
        - Draw only the essential CONTOURS/outline — no shading, no fills, no hatching.
        - Make each stroke a single continuous line the way a person would draw it in one motion.
        - Do not add text or captions unless explicitly asked.
        - Leave a small margin (~0.05) from the canvas edges.

        Return ONLY the structured object. Do not include commentary.
    """.trimIndent()

    /** Builds the per-request user instruction text (excludes any image block). */
    fun userText(request: GenerationRequest): String = buildString {
        appendLine("Instruction: ${request.prompt.trim().ifEmpty { "draw a small, fun doodle" }}")
        appendLine("Canvas aspect ratio (w/h): ${"%.3f".format(request.canvasAspect)}")

        val region = request.targetRegion
        if (region != null && region.isValid()) {
            val relW = region.width.toFloat() / request.canvasWidthPx.coerceAtLeast(1)
            val relH = region.height.toFloat() / request.canvasHeightPx.coerceAtLeast(1)
            appendLine(
                "The doodle will be placed over a target region roughly " +
                    "${"%.2f".format(relW)} wide by ${"%.2f".format(relH)} tall " +
                    "(relative to the screen). Compose the doodle to read well at that shape.",
            )
        }

        val snippet = request.lastMessageText?.trim()?.take(120)
        if (!snippet.isNullOrEmpty()) {
            appendLine("For context, the nearby message text is: \"$snippet\".")
        }

        if (request.hasReferenceImage) {
            appendLine(
                "A reference image is attached. Trace its main outline into a clean, " +
                    "single-color doodle — capture the essential shape, drop detail and color.",
            )
        }

        if (request.seed != null) {
            appendLine("Variation seed: ${request.seed} (produce a fresh take, not a copy of prior ones).")
        }
    }.trim()
}
