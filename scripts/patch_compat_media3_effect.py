"""Add the video frame transformations expected by the 5.8.7 Media3 shader."""

import argparse
import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile


ORIGINAL_SHA256 = "65bfe3d672522ff66cfa811c896ab6b2a01f606c78a193f772bc67ea017c6d96"
PATCHED_SHA256 = "c92fc4098015b5840c9cd3e89a96aee57ddffc2debb31cdd432006efc8202fb0"
SHADER = "res/raw/vertex_shader_video_adjustment_es2.glsl"


def patch(archive: Path) -> None:
    digest = hashlib.sha256(archive.read_bytes()).hexdigest()
    if digest == PATCHED_SHA256:
        return
    if digest != ORIGINAL_SHA256:
        raise SystemExit(f"Unexpected Media3 effect AAR SHA-256: {digest}")

    with TemporaryDirectory(dir=archive.parent) as temporary:
        output = Path(temporary) / archive.name
        with ZipFile(archive) as source, ZipFile(output, "w") as target:
            for entry in source.infolist():
                data = source.read(entry)
                if entry.filename == SHADER:
                    shader = data.decode("utf-8").replace("\r", "")
                    shader = shader.replace(
                        "attribute vec4 aFramePosition;",
                        "attribute vec4 aFramePosition;\n"
                        "uniform mat4 uTransformationMatrix;\n"
                        "uniform mat4 uTexTransformationMatrix;",
                    )
                    shader = shader.replace(
                        "  gl_Position = aFramePosition;\n"
                        "  vTexSamplingCoord = aFramePosition.xy * 0.5 + 0.5;",
                        "  gl_Position = uTransformationMatrix * aFramePosition;\n"
                        "  vec2 uv = aFramePosition.xy * 0.5 + 0.5;\n"
                        "  vTexSamplingCoord = (uTexTransformationMatrix * vec4(uv, 0.0, 1.0)).xy;",
                    )
                    data = shader.encode("utf-8")
                target.writestr(entry, data)
        if hashlib.sha256(output.read_bytes()).hexdigest() != PATCHED_SHA256:
            raise SystemExit("Patched effect AAR SHA-256 did not match")
        output.replace(archive)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path, help="path to lib-effect-release.aar")
    patch(parser.parse_args().archive)
