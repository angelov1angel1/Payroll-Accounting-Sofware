
try { 
    uv -V | Out-Null; $uv_check = 0
} catch { $uv_check = 1 } 
try { 
    npx -v | Out-Null; $pr_check = 0 
} catch { $pr_check = 1 }
try { 
    clang-format --version | Out-Null; $pr_check = 0
} catch { $cl_check = 1 }

if ( $pr_check -eq 1 -or $cl_check -eq 1) {
    $anwser = Read-Host "There are some tools that are not instlled.
    Would you like to install them (In addition uv will get installed to) [y/n]: "
    if ($anwser -eq "y" ) {
        if ($uv_check -ne 0) {
            powershell -ExecutionPolicy ByPass -c "irm https://astral.sh/uv/install.ps1 | iex" 
        }

        $env:Path += ";$HOME\.local\bin"

        if ($pr_check -ne 0 ) {
            uv tool install nodejs-wheel
        } 
        if ($cl_check -ne 0) {
            uv tool install clang-format==18.1.3
        }

        $env:Path += ";$HOME\.local\bin"

    } else {
        Write-Host "The necessery tools are missing to format the code "
        exit;
    }
}

cd "$PSScriptRoot\..\.."
npx --yes prettier@3.10.3 --write frontend
clang-format -i --style="{BasedOnStyle: Google, IndentWidth: 4}" (Get-ChildItem backend\src -Recurse -Filter *.java).FullName

