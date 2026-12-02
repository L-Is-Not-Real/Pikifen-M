import re, pathlib
p = pathlib.Path("source/source/core/shaders_source.cpp")
s = p.read_text()

def rep(old, new):
    global s
    print(s.count(old), "x", repr(old))
    s = s.replace(old, new)

def rex(pat, new):
    global s
    s, n = re.subn(pat, new, s, flags=re.M)
    print(n, "x", pat)

rep("#version 130", "#version 100")
rep("precision mediump float;",
    "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif")
rex(r"^[ \t]*in (vec[234]) (al_\w+);", r"attribute \1 \2;")
rex(r"^[ \t]*(?:in|out) (vec[234]) (varying_\w+);", r"varying \1 \2;")
rep("out vec4 frag_color;", "")
rep("frag_color =", "gl_FragColor =")
rex(r"\btexture\(", "texture2D(")
rep("1 - colorizer_weight", "1.0 - colorizer_weight")
rep("float x = 0;", "float x = 0.0;")
rep("shine_scale += 1;", "shine_scale += 1.0;")
rep("shine_scale /= 2;", "shine_scale /= 2.0;")
rep("(1 / (shine_max_threshold", "(1.0 / (shine_max_threshold")
rep("(1 / max(0.1", "(1.0 / max(0.1")
rep("raw_noise_value * 2), 0)", "raw_noise_value * 2.0), 0.0)")

m = re.search(r'(const char\* COLORIZER_FRAG_SHADER = R"\()(.*?)(\)";)', s, re.S)
print("colorizer encontrado:", bool(m))
if m:
    body = m.group(2).replace(
        "#version 100",
        "#version 100\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif",
        1)
    s = s[:m.start(2)] + body + s[m.end(2):]

m = re.search(r'(const char\* ONION_FRAG_SHADER = R"\()(.*?)(\)";)', s, re.S)
print("onion encontrado:", bool(m))
simple_onion = '''
#version 100
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 varying_texcoord;
varying vec4 varying_color;
uniform float area_time;
uniform vec2 distortion_amount;
uniform float alpha;
uniform sampler2D colormap;
uniform float brightness;
void main() {
  vec4 final_pixel = texture2D(colormap, vec2(0.5, 0.0));
  final_pixel.a = alpha;
  final_pixel.r *= brightness;
  final_pixel.g *= brightness;
  final_pixel.b *= brightness;
  gl_FragColor = final_pixel;
}
'''
if m:
    s = s[:m.start(2)] + simple_onion + s[m.end(2):]

p.write_text(s)
