#!/usr/bin/env bash
# Builds the offline bundle: every image for v1.0.0 and v1.1.0 (linux/amd64), the compose file,
# the configuration and INSTALL.md, plus SHA256SUMS. Needs git, docker and network access to the
# registries; the result needs neither.
set -euo pipefail

VERSIONS=("1.0.0" "1.1.0")
PLATFORM="linux/amd64"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="${ROOT}/bundle"
STAGE="${OUT}/perimeter"
WORK="$(mktemp -d)"
trap 'rm -rf "${WORK}"' EXIT

rm -rf "${OUT}"
mkdir -p "${STAGE}"

images=()
for version in "${VERSIONS[@]}"; do
    git -C "${ROOT}" rev-parse --verify --quiet "v${version}^{commit}" >/dev/null \
        || { echo "tag v${version} is missing" >&2; exit 1; }
    mkdir -p "${WORK}/${version}"
    git -C "${ROOT}" archive "v${version}" backend console | tar -x -C "${WORK}/${version}"
    for component in backend console; do
        docker build --platform "${PLATFORM}" -t "perimeter-${component}:${version}" "${WORK}/${version}/${component}"
        images+=("perimeter-${component}:${version}")
    done
done

mkdir -p "${WORK}/release"
git -C "${ROOT}" archive "v${VERSIONS[-1]}" deploy INSTALL.md docs/CR-1.md docs/RUNBOOK.md | tar -x -C "${WORK}/release"
cp -r "${WORK}/release/deploy/." "${STAGE}/"
cp "${WORK}/release/INSTALL.md" "${WORK}/release/docs/CR-1.md" "${WORK}/release/docs/RUNBOOK.md" "${STAGE}/"

while read -r image; do
    docker pull --platform "${PLATFORM}" "${image}"
    images+=("${image}")
done < <(grep -E '^\s+image:' "${STAGE}/compose.yaml" | grep -v perimeter- | awk '{print $2}' | sort -u)

for image in "${images[@]}"; do
    architecture="$(docker image inspect "${image}" --format '{{.Os}}/{{.Architecture}}')"
    [ "${architecture}" = "${PLATFORM}" ] || { echo "${image} is ${architecture}, expected ${PLATFORM}" >&2; exit 1; }
done

docker save -o "${STAGE}/images.tar" "${images[@]}"
tar -C "${OUT}" -czf "${OUT}/perimeter-bundle.tar.gz" perimeter
rm -rf "${STAGE}"
(cd "${OUT}" && sha256sum perimeter-bundle.tar.gz > SHA256SUMS)

echo "bundle ready in ${OUT}:"
ls -lh "${OUT}"
printf '%s\n' "${images[@]}"
