$files = Get-ChildItem -Path C:\Users\matis\IdeaProjects\PSDK\src\main\resources -Filter "*.yml" | Where-Object { $_.Name -notin @('mensagens.yml', 'plugin.yml', 'config.yml', 'database.yml') }

$mensagensYml = "C:\Users\matis\IdeaProjects\PSDK\src\main\resources\mensagens.yml"
$allMessages = Get-Content $mensagensYml -Raw -Encoding UTF8

foreach ($file in $files) {
    $content = Get-Content $file.FullName -Raw -Encoding UTF8
    
    # Try to find MENSAGENS: or MESSAGES:
    if ($content -match '(?ms)^MENSAGENS:\s*
(.*?)(?=^[A-Z_]+:|\Z)') {
        $messagesBlock = $matches[1]
        $category = $file.BaseName.ToUpper()
        
        $allMessages += "

:
$messagesBlock"
        
        # Remove the block from original
        $content = $content -replace '(?ms)^MENSAGENS:\s*
.*?(?=^[A-Z_]+:|\Z)', ''
    } elseif ($content -match '(?ms)^MESSAGES:\s*
(.*?)(?=^[A-Z_]+:|\Z)') {
        $messagesBlock = $matches[1]
        $category = $file.BaseName.ToUpper()
        
        $allMessages += "

:
$messagesBlock"
        
        # Remove the block from original
        $content = $content -replace '(?ms)^MESSAGES:\s*
.*?(?=^[A-Z_]+:|\Z)', ''
    }

    # Trim leading/trailing whitespace
    $content = $content.Trim()

    # Check if file is practically empty (only whitespace and comments)
    if ($content -match '^\s*(#.*)?$' -or [string]::IsNullOrWhiteSpace($content)) {
        Remove-Item $file.FullName -Force
        Write-Output "Deleted empty file: "
    } else {
        Set-Content -Path $file.FullName -Value ($content + "
") -Encoding UTF8
        Write-Output "Updated file: "
    }
}

Set-Content -Path $mensagensYml -Value $allMessages -Encoding UTF8
Write-Output "Updated mensagens.yml"
