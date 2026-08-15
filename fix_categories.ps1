$categories = @("AFK:", "CHAT:", "CLAN:", "COLINA:", "CRATES:", "LIXEIRO:", "PITEMS:", "REGION:", "SHOP:", "STAFF:", "THEPIT:", "VIP-KITS:", "VIP:")
$content = Get-Content C:\Users\matis\IdeaProjects\PSDK\src\main\resources\mensagens.yml -Raw -Encoding UTF8

$i = 0
$content = [System.Text.RegularExpressions.Regex]::Replace($content, '(?m)^:$', {
    if ($i -lt $categories.Length) {
        $cat = $categories[$i]
        $script:i++
        return $cat
    }
    return ":"
})

Set-Content -Path C:\Users\matis\IdeaProjects\PSDK\src\main\resources\mensagens.yml -Value $content -Encoding UTF8
Write-Output "Fixed categories in mensagens.yml"
