"""Type-checks the 1.21.1 sources with javac against cached jars (no Gradle, no heavy-job slot).

python neoforge-1.21.1/tools/javac_check.py [main|verification]
Writes neoforge-1.21.1/build/javac/<set>/{cp,src}.txt and compiles with --release 21 -proc:none.
"""
import glob
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HOME = os.path.expanduser("~")
CACHE = os.path.join(HOME, ".gradle", "caches", "modules-2", "files-2.1")
NEO = "21.1.259"
GROUPS = ["org.lwjgl", "org.spongepowered", "com.google.code.gson", "com.google.guava", "com.mojang", "io.netty",
          "it.unimi.dsi", "net.neoforged", "org.apache.commons", "org.apache.logging.log4j", "org.jetbrains", "org.joml",
          "org.jspecify", "org.ow2.asm", "org.slf4j", "com.google.code.findbugs"]
PINNED = {("net.neoforged.fancymodloader", None): "4.0.", ("mezz.jei", None): "19.64.0.455",
          ("top.theillusivec4.curios", None): "9.5.1+1.21.1"}


def vkey(v):
    return [(0, int(x)) if x.isdigit() else (1, x) for x in re.split(r"[.\-+]", v)]


def pick(gdir, art, prefix=None):
    vers = os.listdir(os.path.join(gdir, art))
    if prefix:
        vers = [v for v in vers if v.startswith(prefix)]
    if not vers:
        return []
    v = sorted(vers, key=vkey)[-1]
    return [j for j in glob.glob(os.path.join(gdir, art, v, "*", "*.jar"))
            if not j.endswith(("-sources.jar", "-javadoc.jar", "-all.jar", "-processor.jar")) and "natives" not in j]


def jars():
    out = []
    for g in GROUPS:
        gdir = os.path.join(CACHE, g)
        if not os.path.isdir(gdir):
            continue
        for art in os.listdir(gdir):
            if g == "net.neoforged" and art in ("neoforge", "minecraft-dependencies"):
                continue
            # 1.21.1 runs authlib 6.0 (GameProfile.getName); newer caches hold the 26.x record form.
            out += pick(gdir, art, "6.0." if (g, art) == ("com.mojang", "authlib") else None)
    fml = os.path.join(CACHE, "net.neoforged.fancymodloader")
    for art in os.listdir(fml):
        out += pick(fml, art, "4.0.")
    jei = os.path.join(CACHE, "mezz.jei")
    for art in ("jei-1.21.1-common-api", "jei-1.21.1-neoforge-api"):
        out += pick(jei, art, "19.64.0.455")
    out += pick(os.path.join(CACHE, "top.theillusivec4.curios"), "curios-neoforge", "9.5.1+1.21.1")
    out += pick(os.path.join(CACHE, "net.fabricmc"), "sponge-mixin", "0.15.")
    out += pick(os.path.join(CACHE, "io.github.llamalad7"), "mixinextras-common", "0.4.")
    return out


def main():
    which = sys.argv[1] if len(sys.argv) > 1 else "main"
    out = os.path.join(ROOT, "build", "javac", which)
    os.makedirs(out, exist_ok=True)
    patched = glob.glob(os.path.join(ROOT, "build", "moddev", "artifacts", f"neoforge-{NEO}.jar")) or \
        glob.glob(f"../Automagy/neoforge-1.21.1/build/moddev/artifacts/neoforge-{NEO}.jar")
    cp = patched + glob.glob(os.path.join(ROOT, "libs", "*.jar")) + jars()
    if which != "main":
        cp.insert(0, os.path.join(ROOT, "build", "javac", "main", "classes"))
    with open(os.path.join(out, "cp.txt"), "w") as f:
        f.write("-cp \"" + ";".join(p.replace("\\", "/") for p in cp) + "\"\n")
    srcs = glob.glob(os.path.join(ROOT, "src", which, "java", "**", "*.java"), recursive=True)
    with open(os.path.join(out, "src.txt"), "w") as f:
        f.write("\n".join("\"" + s.replace("\\", "/") + "\"" for s in srcs) + "\n")
    cmd = ["javac", "--release", "21", "-proc:none", "-nowarn", "-Xmaxerrs", "2000", "-encoding", "UTF-8",
           "-d", os.path.join(out, "classes"), "@" + os.path.join(out, "cp.txt"), "@" + os.path.join(out, "src.txt")]
    sys.exit(subprocess.run(cmd).returncode)


if __name__ == "__main__":
    main()
