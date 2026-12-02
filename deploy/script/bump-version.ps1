param(
    [Parameter(Mandatory=$true)][string]$baseDir,
    [Parameter(Mandatory=$true)][string]$version
)

$ErrorActionPreference = "Stop"
. "$PSScriptRoot/_invoke-checked.ps1"
Write-Host "Upgrade to version: ${version}"

$backendDir = "$baseDir/pathfinder-be"
$frontendDir = "$baseDir/pathfinder-fe"

# update backend
Set-Location $backendDir
Invoke-Checked { mvn versions:set "-DnewVersion=${version}" "-DgenerateBackupPoms=false" }
Invoke-Checked { mvn dependency:tree "-DoutputFile=dependencies-tree.txt" }
Invoke-Checked { mvn dependency:tree "-DoutputFile=dependencies-tree-verbose.txt" -Dverbose }
Invoke-Checked { mvn dependency:list "-DoutputFile=dependencies-list.txt" "-Dsort" "-Dstyle.color=never" }
Invoke-Checked { git add pom.xml dependencies-tree.txt dependencies-list.txt dependencies-tree-verbose.txt }

# update frontend
Set-Location $frontendDir
Invoke-Checked { pnpm version $version --no-git-tag-version --no-git-checks }
Invoke-Checked { git add package.json }

# versioning
Set-Location $baseDir
Invoke-Checked { git commit -m "v${version}" }
Invoke-Checked { git tag -a "v${version}" -m "v${version}" }
Invoke-Checked { git push --tags origin main }

Write-Host "gh release create ""v${version}"" --generate-notes ""$backendDir/dependencies-tree.txt"" ""$backendDir/dependencies-list.txt"
Invoke-Checked { gh release create "v${version}" --generate-notes "$backendDir/dependencies-tree.txt" "$backendDir/dependencies-list.txt" }

Write-Host "Version ${version} published to GitHub."
