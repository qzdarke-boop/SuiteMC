$content = Get-Content C:\Users\matis\IdeaProjects\PSDK\src\main\java\com\psdk\PSDK.java -Raw -Encoding UTF8

# Replace renamed imports
$content = $content -replace 'import com.psdk.crates.SetCratesCommand;', 'import com.psdk.crates.SetCrateCommand;'
$content = $content -replace 'import com.psdk.colina.RemoverColinaCommand;', 'import com.psdk.colina.RemoveColinaCommand;'
$content = $content -replace 'import com.psdk.colina.SetarColinaCommand;', 'import com.psdk.colina.SetColinaCommand;'
$content = $content -replace 'import com.psdk.social.SociasCommand;', 'import com.psdk.social.SociaisCommand;'
$content = $content -replace 'import com.psdk.economy.EcoCommand;', 'import com.psdk.economy.CoinManagerCommand;
import com.psdk.economy.TokenManagerCommand;'

# Remove deleted imports
$content = $content -replace '(?m)^import com\.psdk\.thepit\.SetDeathCommand;\s*?
', ''
$content = $content -replace '(?m)^import com\.psdk\.util\.EcSeeCommand;\s*?
', ''
$content = $content -replace '(?m)^import com\.psdk\.staff\..*;\s*?
', ''

# Remove deathSpawnLocation field
$content = $content -replace '(?m)^\s*private Location deathSpawnLocation;\s*?
', ''
$content = $content -replace '(?m)^\s*loadDeathSpawnLocation\(\);\s*?
', ''

# Remove staff commands and netMonitor instantiation
$content = $content -replace '(?ms)\s*NetworkTrafficMonitor netMonitor = new NetworkTrafficMonitor\(this\);.*?registerCmd\("staffhud", new StaffHudCommand\(this, netMonitor\)\);\s*', '
        '

# Update eco command registration
$content = $content -replace 'registerCmd\("eco",\s*new EcoCommand\(this\)\);', 'registerCmd("coinmanager", new CoinManagerCommand(this));
        registerCmd("tokenmanager", new TokenManagerCommand(this));'

# Update renamed commands registrations
$content = $content -replace 'registerCmd\("setarcolina", new SetarColinaCommand\(this\)\);', 'registerCmd("setcolina", new SetColinaCommand(this));'
$content = $content -replace 'registerCmd\("removercolina", new RemoverColinaCommand\(this\)\);', 'registerCmd("removecolina", new RemoveColinaCommand(this));'
$content = $content -replace 'registerCmd\("setcrates", new SetCratesCommand\(this\)\);', 'registerCmd("setcrate", new SetCrateCommand(this));'
$content = $content -replace 'registerCmd\("socias", new SociasCommand\(\)\);', 'registerCmd("sociais", new SociaisCommand());'

# Remove deleted commands registrations
$content = $content -replace '(?m)^\s*registerCmd\("setdeath", new SetDeathCommand\(this\)\);\s*?
', ''
$content = $content -replace '(?m)^\s*registerCmd\("staff", new StaffCommand\(this\)\);\s*?
', ''
$content = $content -replace '(?m)^\s*registerCmd\("sc", new com\.psdk\.staff\.StaffChatCommand\(\)\);\s*?
', ''

# Remove ecsee and invsee blocks
$content = $content -replace '(?ms)\s*com\.psdk\.util\.EcSeeCommand ecSee = new com\.psdk\.util\.EcSeeCommand\(this\);.*?getServer\(\)\.getPluginManager\(\)\.registerEvents\(ecSee, this\);\s*//.*?\s*', '
        '
$content = $content -replace '(?ms)\s*com\.psdk\.staff\.InvSeeCommand invSee = new com\.psdk\.staff\.InvSeeCommand\(this\);.*?getServer\(\)\.getPluginManager\(\)\.registerEvents\(new com\.psdk\.staff\.InvSeeListener\(this\), this\);\s*', '
        '

# Remove staff listeners
$content = $content -replace '(?ms)\s*getServer\(\)\.getPluginManager\(\)\.registerEvents\(new StaffCommandLogListener\(this\), this\);\s*', '
        '
$content = $content -replace '(?ms)\s*getServer\(\)\.getPluginManager\(\)\.registerEvents\(new com\.psdk\.staff\.LastCmdGUIListener\(this\), this\);\s*//.*?\s*', '
        '
$content = $content -replace '(?ms)\s*getServer\(\)\.getPluginManager\(\)\.registerEvents\(new com\.psdk\.staff\.PromoterRestrictionListener\(this\), this\);\s*//.*?\s*', '
        '

# Remove deathSpawnLocation getter and setter
$content = $content -replace '(?m)^\s*public Location getDeathSpawnLocation\(\) \{ return deathSpawnLocation; \}\s*?
', ''
$content = $content -replace '(?ms)\s*public void setDeathSpawnLocation\(Location loc\).*?}\s*}', ''
$content = $content -replace '(?ms)\s*private void loadDeathSpawnLocation\(\).*?}\s*}', ''

# Remove matchesWorld(world, deathSpawnLocation)
$content = $content -replace '(?m)^\s*if \(matchesWorld\(world, deathSpawnLocation\)\) return true;\s*?
', ''

Set-Content C:\Users\matis\IdeaProjects\PSDK\src\main\java\com\psdk\PSDK.java -Value $content -Encoding UTF8
