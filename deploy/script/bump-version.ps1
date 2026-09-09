param(
    [Parameter(Mandatory=$true)][string]$baseDir,
    [Parameter(Mandatory=$true)][string]$version
)

$ErrorActionPreference = "Stop"
Write-Host "Upgrade to version: ${version}"

$backendDir = "$baseDir/pathfinder-be"
$frontendDir = "$baseDir/pathfinder-fe"

# update backend
Set-Location $backendDir
mvn versions:set "-DnewVersion=${version}" "-DgenerateBackupPoms=false"
mvn dependency:tree "-DoutputFile=dependencies-tree.txt"
mvn dependency:tree "-DoutputFile=dependencies-tree-verbose.txt" -Dverbose
mvn dependency:list "-DoutputFile=dependencies-list.txt" "-Dsort" "-Dstyle.color=never"
git add pom.xml dependencies-tree.txt dependencies-list.txt dependencies-tree-verbose.txt

# update frontend
Set-Location $frontendDir
pnpm version $version --no-git-tag-version --no-git-checks
git add package.json

# versioning
Set-Location $baseDir
git commit -m "v${version}"
git tag -a "v${version}" -m "v${version}"
git push --tags origin main

Write-Host "gh release create ""v${version}"" --generate-notes ""$backendDir/dependencies-tree.txt"" ""$backendDir/dependencies-list.txt"
gh release create "v${version}" --generate-notes "$backendDir/dependencies-tree.txt" "$backendDir/dependencies-list.txt"

Write-Host "Version ${version} published to GitHub."
