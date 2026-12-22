#!/usr/bin/env bash

set -euo pipefail

repository=${1:-snapshot}
repo_root=$(cd "$(dirname "$0")/.." && pwd -P)
version=$("$repo_root/mvnw" -q -N -B help:evaluate -Dexpression=project.version -DforceStdout |
  sed -n 's/^\[INFO\] \[stdout\] //p' | tail -1)

case "$repository" in
snapshot)
  repository_id=2624322-snapshot-3EoOv3
  repository_url=https://packages.aliyun.com/6927b116e6c3e0425dbdf60d/maven/2624322-snapshot-3eoov3
  ;;
release)
  repository_id=2624322-release-6F6h6R
  repository_url=https://packages.aliyun.com/6927b116e6c3e0425dbdf60d/maven/2624322-release-6f6h6r
  ;;
*)
  echo "ERROR: repository must be snapshot or release" >&2
  exit 1
  ;;
esac

if ! mvn -version | head -1 | grep -Eq 'Apache Maven 3\.'; then
  echo "ERROR: the Maven 4 upload bridge requires Maven 3 on PATH" >&2
  exit 1
fi

stage_dir=$(mktemp -d "${TMPDIR:-/tmp}/ddd4j-boot-deploy-${version}.XXXXXX")
artifact_list="$stage_dir/artifacts.txt"

cd "$repo_root"
report_dir="${DDD4J_REPORT_DIR:-$repo_root/target/release-quality}"
# Re-evaluate the exact build and stage only audited consumer POM/JAR bytes.
./scripts/verify-license-policy.sh
python3 -B scripts/distribution_license.py "$report_dir/licenses/distribution-manifest.json" \
  "$stage_dir" "$version" >"$artifact_list"

if [[ ! -s "$artifact_list" ]]; then
  echo "ERROR: no audited ddd4j-boot ${version} artifacts were found" >&2
  exit 1
fi

export version stage_dir repository_id repository_url
xargs -P 4 -I '{}' bash -c '
  set -euo pipefail
  artifact_id=$1
  jar="$stage_dir/$artifact_id.jar"
  sources="$stage_dir/$artifact_id.sources.jar"
  cd "$stage_dir"
  if [[ -f "$jar" ]]; then
    attachments=()
    if [[ -f "$sources" ]]; then
      attachments=(
        "-Dfiles=$sources"
        -Dclassifiers=sources
        -Dtypes=jar
      )
    fi
    mvn -q -B org.apache.maven.plugins:maven-deploy-plugin:3.1.4:deploy-file \
      "-Dfile=$stage_dir/$artifact_id.jar" \
      "-DpomFile=$stage_dir/$artifact_id.pom" \
      -DgroupId=io.ddd4j.boot \
      "-DartifactId=$artifact_id" \
      "-Dversion=$version" \
      -Dpackaging=jar \
      "${attachments[@]}" \
      "-DrepositoryId=$repository_id" \
      "-Durl=$repository_url"
  else
    mvn -q -B org.apache.maven.plugins:maven-deploy-plugin:3.1.4:deploy-file \
      "-Dfile=$stage_dir/$artifact_id.pom" \
      "-DpomFile=$stage_dir/$artifact_id.pom" \
      -DgroupId=io.ddd4j.boot \
      "-DartifactId=$artifact_id" \
      "-Dversion=$version" \
      -Dpackaging=pom \
      "-DrepositoryId=$repository_id" \
      "-Durl=$repository_url"
  fi
  echo "DEPLOYED $artifact_id:$version"
' bash '{}' <"$artifact_list"
