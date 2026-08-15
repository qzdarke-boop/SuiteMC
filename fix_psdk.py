import re

with open('src/main/java/com/psdk/PSDK.java', 'r', encoding='utf-8') as f:
    code = f.read()

# Imports
code = code.replace('import com.psdk.economy.EcoCommand;', 'import com.psdk.economy.CoinManagerCommand;\nimport com.psdk.economy.TokenManagerCommand;')
code = code.replace('import com.psdk.crates.SetCratesCommand;', 'import com.psdk.crates.SetCrateCommand;')
code = code.replace('import com.psdk.thepit.SetDeathCommand;\n', '')
code = code.replace('import com.psdk.colina.RemoverColinaCommand;', 'import com.psdk.colina.RemoveColinaCommand;')
code = code.replace('import com.psdk.colina.SetarColinaCommand;', 'import com.psdk.colina.SetColinaCommand;')
code = code.replace('import com.psdk.util.EcSeeCommand;\n', '')
code = code.replace('import com.psdk.social.SociasCommand;', 'import com.psdk.social.SociaisCommand;')
code = re.sub(r'import com\.psdk\.staff\..*;\n', '', code)

# Fields
code = code.replace('    private StaffManager staffManager;\n', '')
code = code.replace('    private Location deathSpawnLocation;\n', '')

# Instantiations
code = code.replace('        loadDeathSpawnLocation();\n', '')
code = code.replace('        staffManager = new StaffManager(this);\n', '')

# Network monitor
code = re.sub(r'        NetworkTrafficMonitor netMonitor = new NetworkTrafficMonitor\(this\);\s*getServer\(\)\.getPluginManager\(\)\.registerEvents\(netMonitor, this\);\s*netMonitor\.injectOnline\(\);\s*registerCmd\("staffhud", new StaffHudCommand\(this, netMonitor\)\);\n', '', code)

# Commands
code = code.replace('        registerCmd("setspawn", new SetSpawnCommand(this));\n', '        registerCmd("setspawn", new SetSpawnCommand(this));\n        registerCmd("setcrate", new SetCrateCommand(this));\n')
code = code.replace('        registerCmd("eco",    new EcoCommand(this));\n', '        registerCmd("coinmanager", new CoinManagerCommand(this));\n        registerCmd("tokenmanager", new TokenManagerCommand(this));\n')
code = code.replace('        registerCmd("setarcolina", new SetarColinaCommand(this));\n', '        registerCmd("setcolina", new SetColinaCommand(this));\n')
code = code.replace('        registerCmd("removercolina", new RemoverColinaCommand(this));\n', '        registerCmd("removecolina", new RemoveColinaCommand(this));\n')
code = code.replace('        registerCmd("setcrates", new SetCratesCommand(this));\n', '')
code = code.replace('        registerCmd("setdeath", new SetDeathCommand(this));\n', '')
code = code.replace('        registerCmd("staff", new StaffCommand(this));\n', '')
code = code.replace('        registerCmd("sc", new com.psdk.staff.StaffChatCommand());\n', '')

# EcSee / InvSee blocks
code = re.sub(r'        com\.psdk\.util\.EcSeeCommand ecSee = new com\.psdk\.util\.EcSeeCommand\(this\);\s*registerCmd\("ecsee", ecSee\);\s*getServer\(\)\.getPluginManager\(\)\.registerEvents\(ecSee, this\);\s*// listener que salva a EC editada \(online/offline\)\n', '', code)
code = re.sub(r'        com\.psdk\.staff\.InvSeeCommand invSee = new com\.psdk\.staff\.InvSeeCommand\(this\);\s*registerCmd\("invsee", invSee\);\s*getServer\(\)\.getPluginManager\(\)\.registerEvents\(new com\.psdk\.staff\.InvSeeListener\(this\), this\);\n', '', code)
code = code.replace('        registerCmd("socias", new SociasCommand());\n', '        registerCmd("sociais", new SociaisCommand());\n')

# Listeners
code = code.replace('        getServer().getPluginManager().registerEvents(new StaffCommandLogListener(this), this);\n', '')
code = re.sub(r'        getServer\(\)\.getPluginManager\(\)\.registerEvents\(new com\.psdk\.staff\.LastCmdGUIListener\(this\), this\); // pagin.*?\n', '', code)
code = re.sub(r'        getServer\(\)\.getPluginManager\(\)\.registerEvents\(new com\.psdk\.staff\.PromoterRestrictionListener\(this\), this\);\s*// trava abuso do cargo promoter\n', '', code)

# Getters / Setters
code = code.replace('    public Location getDeathSpawnLocation() { return deathSpawnLocation; }\n', '')
code = code.replace('    public StaffManager getStaffManager() { return staffManager; }\n', '')

code = code.replace('        if (matchesWorld(world, deathSpawnLocation)) return true;\n', '')

code = re.sub(r'    public void setDeathSpawnLocation.*?}\s*}\n\n', '', code, flags=re.DOTALL)
code = re.sub(r'    private void loadDeathSpawnLocation.*?}\s*}\n}\n', '}\n', code, flags=re.DOTALL)

with open('src/main/java/com/psdk/PSDK.java', 'w', encoding='utf-8') as f:
    f.write(code)

