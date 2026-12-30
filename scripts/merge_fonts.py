import sys, glob, os, tempfile
from fontTools.ttLib import TTFont
from fontTools.merge import Merger, Options
src, out = sys.argv[1], sys.argv[2]
files = sorted(glob.glob(os.path.join(src, "*.woff2")))
tmp = tempfile.mkdtemp()
paths = []
for i, f in enumerate(files):
    ft = TTFont(f); ft.flavor = None
    p = os.path.join(tmp, f"{i}.ttf"); ft.save(p); paths.append(p)
opts = Options(drop_tables=["vmtx","vhea","DSIG","GSUB","GPOS","GDEF"])
m = Merger(options=opts)
font = m.merge(paths)
font.save(out)
f2 = TTFont(out)
print(out, len(f2.getGlyphOrder()), "glyphs", len(f2.getBestCmap()), "cmap", os.path.getsize(out))
