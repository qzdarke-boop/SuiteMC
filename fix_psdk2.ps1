$lines = Get-Content C:\Users\matis\IdeaProjects\PSDK\src\main\java\com\psdk\PSDK.java -Encoding UTF8
$newLines = @()
$skipMode = 0

foreach ($line in $lines) {
    if ($line -match 'import com.psdk.economy.EcoCommand;') {
        $newLines += 'import com.psdk.economy.CoinManagerCommand;'
        $newLines += 'import com.psdk.economy.TokenManagerCommand;'
        continue
    }
    if ($line -match 'import com.psdk.crates.SetCratesCommand;') {
        $newLines += 'import com.psdk.crates.SetCrateCommand;'
        continue
    }
    if ($line -match 'import com.psdk.colina.RemoverColinaCommand;') {
        $newLines += 'import com.psdk.colina.RemoveColinaCommand;'
        continue
    }
    if ($line -match 'import com.psdk.colina.SetarColinaCommand;') {
        $newLines += 'import com.psdk.colina.SetColinaCommand;'
        continue
    }
    if ($line -match 'import com.psdk.social.SociasCommand;') {
        $newLines += 'import com.psdk.social.SociaisCommand;'
        continue
    }
    
    # Remove imports
    if ($line -match 'import com.psdk.thepit.SetDeathCommand;') { continue }
    if ($line -match 'import com.psdk.util.EcSeeCommand;') { continue }
    if ($line -match 'import com.psdk.staff.') { continue }

    # Fields & Instantiations
    if ($line -match 'private StaffManager staffManager;') { continue }
    if ($line -match 'private Location deathSpawnLocation;') { continue }
    if ($line -match 'loadDeathSpawnLocation\(\);') { continue }
    if ($line -match 'staffManager = new StaffManager\(this\);') { continue }
    
    # Netmonitor
    if ($line -match 'NetworkTrafficMonitor netMonitor = new NetworkTrafficMonitor\(this\);') { $skipMode = 1; continue }
    if ($skipMode -eq 1 -and $line -match 'netMonitor.injectOnline\(\);') { continue }
    if ($skipMode -eq 1 -and $line -match 'registerCmd\("staffhud", new StaffHudCommand\(this, netMonitor\)\);') { $skipMode = 0; continue }

    # Commands
    if ($line -match 'registerCmd\("eco",\s*new EcoCommand\(this\)\);') {
        $newLines += '        registerCmd("coinmanager", new CoinManagerCommand(this));'
        $newLines += '        registerCmd("tokenmanager", new TokenManagerCommand(this));'
        continue
    }
    if ($line -match 'registerCmd\("setspawn", new SetSpawnCommand\(this\)\);') {
        $newLines += '        registerCmd("setspawn", new SetSpawnCommand(this));'
        $newLines += '        registerCmd("setcrate", new SetCrateCommand(this));'
        continue
    }
    if ($line -match 'registerCmd\("setarcolina", new SetarColinaCommand\(this\)\);') {
        $newLines += '        registerCmd("setcolina", new SetColinaCommand(this));'
        continue
    }
    if ($line -match 'registerCmd\("removercolina", new RemoverColinaCommand\(this\)\);') {
        $newLines += '        registerCmd("removecolina", new RemoveColinaCommand(this));'
        continue
    }
    if ($line -match 'registerCmd\("socias", new SociasCommand\(\)\);') {
        $newLines += '        registerCmd("sociais", new SociaisCommand());'
        continue
    }
    
    if ($line -match 'registerCmd\("setcrates", new SetCratesCommand\(this\)\);') { continue }
    if ($line -match 'registerCmd\("setdeath", new SetDeathCommand\(this\)\);') { continue }
    if ($line -match 'registerCmd\("staff", new StaffCommand\(this\)\);') { continue }
    if ($line -match 'registerCmd\("sc", new com.psdk.staff.StaffChatCommand\(\)\);') { continue }

    # EcSee / InvSee
    if ($line -match 'com.psdk.util.EcSeeCommand ecSee = new com.psdk.util.EcSeeCommand\(this\);') { $skipMode = 2; continue }
    if ($skipMode -eq 2 -and $line -match 'registerCmd\("ecsee", ecSee\);') { continue }
    if ($skipMode -eq 2 -and $line -match 'getServer\(\).getPluginManager\(\).registerEvents\(ecSee, this\);') { $skipMode = 0; continue }

    if ($line -match 'com.psdk.staff.InvSeeCommand invSee = new com.psdk.staff.InvSeeCommand\(this\);') { $skipMode = 3; continue }
    if ($skipMode -eq 3 -and $line -match 'registerCmd\("invsee", invSee\);') { continue }
    if ($skipMode -eq 3 -and $line -match 'getServer\(\).getPluginManager\(\).registerEvents\(new com.psdk.staff.InvSeeListener\(this\), this\);') { $skipMode = 0; continue }

    # Listeners
    if ($line -match 'getServer\(\).getPluginManager\(\).registerEvents\(new StaffCommandLogListener\(this\), this\);') { continue }
    if ($line -match 'getServer\(\).getPluginManager\(\).registerEvents\(new com.psdk.staff.LastCmdGUIListener\(this\), this\);') { continue }
    if ($line -match 'getServer\(\).getPluginManager\(\).registerEvents\(new com.psdk.staff.PromoterRestrictionListener\(this\), this\);') { continue }

    # Getters
    if ($line -match 'public Location getDeathSpawnLocation\(\) \{ return deathSpawnLocation; \}') { continue }
    if ($line -match 'public StaffManager getStaffManager\(\) \{ return staffManager; \}') { continue }
    if ($line -match 'if \(matchesWorld\(world, deathSpawnLocation\)\) return true;') { continue }

    # Set deathSpawnLocation block
    if ($line -match 'public void setDeathSpawnLocation\(Location loc\) \{') { $skipMode = 4; continue }
    if ($skipMode -eq 4) {
        if ($line -match '^\s*\}\s*$') { $skipMode = 0 }
        continue
    }

    # loadDeathSpawnLocation block
    if ($line -match 'private void loadDeathSpawnLocation\(\) \{') { $skipMode = 5; continue }
    if ($skipMode -eq 5) {
        if ($line -match '^\s*\}\s*$') {
            # Let's be naive, since I know the method ends right before the closing brace of the class.
            # Actually, I'll just skip 21 lines since it's 22 lines long
        }
        continue
    }

    $newLines += $line
}

# The loadDeathSpawnLocation block can be skipped with skipMode=5 but detecting the end is tricky.
# I will use regex on the joined string for loadDeathSpawnLocation.

$content = $newLines -join "
"
$content = $content -replace '(?s)\s*private void loadDeathSpawnLocation\(\).*?\}\s*\}\s*\}\n\}', "
}"

Set-Content C:\Users\matis\IdeaProjects\PSDK\src\main\java\com\psdk\PSDK.java -Value $content -Encoding UTF8
