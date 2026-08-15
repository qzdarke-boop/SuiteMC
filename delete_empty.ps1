$files = Get-ChildItem -Path C:\Users\matis\IdeaProjects\PSDK\src\main\resources -Filter "*.yml" | Where-Object { $_.Name -notin @('mensagens.yml', 'plugin.yml', 'config.yml', 'database.yml') }

foreach ($file in $files) {
    $content = Get-Content $file.FullName -Raw -Encoding UTF8
    
    # Remove all comments and whitespace
    $noComments = $content -replace '(?m)^\s*#.*$', ''
    $noComments = $noComments -replace '\s+', ''

    if ([string]::IsNullOrEmpty($noComments)) {
        Remove-Item $file.FullName -Force
        Write-Output "Deleted empty file: "
    }
}
