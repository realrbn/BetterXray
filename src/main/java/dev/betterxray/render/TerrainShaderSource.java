package dev.betterxray.render;

//? if (fabric || forge) && >=26.4 {
/*import java.util.regex.Pattern;

/^* Rewrites the known vanilla decoder. Unknown layouts keep their original shader. ^/
final class TerrainShaderSource {
    static final String FLAG = "BETTERXRAY_VERTEX_ALPHA";
    private static final Pattern COMMENT = Pattern.compile("//[^\\r\\n]*|/\\*(?s:.*?)(?:\\*\\x2f|\\z)");
    private static final Pattern DECODER = Pattern.compile("\\bVertexData\\s+decodeVertex\\s*\\([^()]*\\)\\s*\\{");
    private static final Pattern POSITION = Pattern.compile("\\bint\\s+posPacked\\s*=\\s*int\\(\\s*packedData1\\.x\\s*\\)\\s*;");
    private static final Pattern COLOR = Pattern.compile(
        "\\bvec4\\s+color\\s*=\\s*vec4\\(\\s*unpackUnorm\\(\\s*colorPacked\\s*\\)\\.yzw\\s*\\*\\s*brightness\\s*,\\s*(1\\.0f?)\\s*\\)\\s*;");

    private TerrainShaderSource() {}

    static String patch(String source) {
        // Preserve offsets so all edits use the original text, including inline comments.
        String code = COMMENT.matcher(source).replaceAll(match -> " ".repeat(match.end() - match.start()));
        var decoder = DECODER.matcher(code);
        var color = COLOR.matcher(code);
        if (!decoder.find() || !color.find() || color.start() < decoder.end()) return source;
        var target = color.toMatchResult();
        String body = code.substring(decoder.end(), target.start());
        if (color.find() || decoder.find() || body.contains("{") || body.contains("}") || body.contains("#")
                || !POSITION.matcher(body).find() || code.contains(FLAG)) return source;

        String original = source.substring(target.start(), target.end());
        String tinted = source.substring(target.start(), target.start(1))
            + "1.0f - float((uint(posPacked) >> 24u) & 0xFFu) / 255.0f"
            + source.substring(target.end(1), target.end());
        return source.substring(0, target.start()) + "\n#ifdef " + FLAG + "\n    " + tinted
            + "\n#else\n    " + original + "\n#endif\n" + source.substring(target.end());
    }
}
*///?}
