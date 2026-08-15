$files = Get-ChildItem -Path C:\Users\matis\IdeaProjects\PSDK\src\main\resources -Filter "*.yml" | Where-Object { $_.Name -notin @('mensagens.yml', 'plugin.yml', 'config.yml', 'database.yml') }

$mensagensYml = "C:\Users\matis\IdeaProjects\PSDK\src\main\resources\mensagens.yml"
$allMessages = Get-Content $mensagensYml -Raw -Encoding UTF8

foreach ($file in $files) {
    $content = Get-Content $file.FullName -Raw -Encoding UTF8
    $modified = $false

    # Try to find MENSAGENS: or MESSAGES: or ANNOUNCEMENTS:
    if ($content -match '(?ms)^MENSAGENS:\s*
(.*?)(?=^[A-Z_]+:|\Z)') {
        $messagesBlock = $matches[1]
        $category = $file.BaseName.ToUpper()
        $allMessages += "

" + $category + ":
" + $messagesBlock
        $content = $content -replace '(?ms)^MENSAGENS:\s*
.*?(?=^[A-Z_]+:|\Z)', ''
        $modified = $true
    } elseif ($content -match '(?ms)^MESSAGES:\s*
(.*?)(?=^[A-Z_]+:|\Z)') {
        $messagesBlock = $matches[1]
        $category = $file.BaseName.ToUpper()
        $allMessages += "

" + $category + ":
" + $messagesBlock
        $content = $content -replace '(?ms)^MESSAGES:\s*
.*?(?=^[A-Z_]+:|\Z)', ''
        $modified = $true
    } elseif ($content -match '(?ms)^ANNOUNCEMENTS:\s*
(.*?)(?=^[A-Z_]+:|\Z)') {
        $messagesBlock = $matches[1]
        $category = "VIP_ANNOUNCEMENTS"
        $allMessages += "

" + $category + ":
" + $messagesBlock
        $content = $content -replace '(?ms)^ANNOUNCEMENTS:\s*
.*?(?=^[A-Z_]+:|\Z)', ''
        $modified = $true
    }

    if ($modified) {
        # Check if file is practically empty (only whitespace and comments)
        $noComments = $content -replace '(?m)^\s*#.*$', ''
        $noComments = $noComments -replace '\s+', ''

        if ([string]::IsNullOrEmpty($noComments)) {
            Remove-Item $file.FullName -Force
            Write-Output ("Deleted empty file: " + $file.Name)
        } else {
            Set-Content -Path $file.FullName -Value ($content.Trim() + "
") -Encoding UTF8
            Write-Output ("Updated file: " + $file.Name)
        }
    }
}

Set-Content -Path $mensagensYml -Value $allMessages -Encoding UTF8
Write-Output "Updated mensagens.yml"
