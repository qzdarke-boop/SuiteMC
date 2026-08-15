import os
import re

basedir = r"C:\Users\matis\IdeaProjects\PSDK\src\main\java\com\psdk\crates"

# 1. Crate.java
crate_file = os.path.join(basedir, "Crate.java")
with open(crate_file, 'r', encoding='utf-8') as f:
    crate_code = f.read()
if "private float customOffsetY" not in crate_code:
    crate_code = crate_code.replace("private float yaw = 0f;", "private float yaw = 0f;\n    private float customOffsetY = 1.8f;")
    crate_code = crate_code.replace("public float getYaw() { return yaw; }", "public float getYaw() { return yaw; }\n    public float getCustomOffsetY() { return customOffsetY; }\n    public void setCustomOffsetY(float customOffsetY) { this.customOffsetY = customOffsetY; }")
    with open(crate_file, 'w', encoding='utf-8') as f:
        f.write(crate_code)
    print("Patched Crate.java")

# 2. CrateManager.java
crate_mgr_file = os.path.join(basedir, "CrateManager.java")
with open(crate_mgr_file, 'r', encoding='utf-8') as f:
    mgr_code = f.read()
if "crate.setCustomOffsetY(" not in mgr_code:
    # Load
    mgr_code = mgr_code.replace("crate.setYaw((float) sec.getDouble(\"yaw\", 0.0));", "crate.setYaw((float) sec.getDouble(\"yaw\", 0.0));\n                crate.setCustomOffsetY((float) sec.getDouble(\"customOffsetY\", 1.8));")
    # Save
    mgr_code = mgr_code.replace("sec.set(\"yaw\", c.getYaw());", "sec.set(\"yaw\", c.getYaw());\n            sec.set(\"customOffsetY\", c.getCustomOffsetY());")
    with open(crate_mgr_file, 'w', encoding='utf-8') as f:
        f.write(mgr_code)
    print("Patched CrateManager.java")

# 3. CaixaCommand.java
cmd_file = os.path.join(basedir, "CaixaCommand.java")
with open(cmd_file, 'r', encoding='utf-8') as f:
    cmd_code = f.read()
if "equalsIgnoreCase(\"setoffset\")" not in cmd_code:
    # Help msg
    cmd_code = cmd_code.replace("sender.sendMessage(mm.deserialize(\" <yellow>/caixa reset <nome>\"));", "sender.sendMessage(mm.deserialize(\" <yellow>/caixa reset <nome>\"));\n            sender.sendMessage(mm.deserialize(\" <yellow>/caixa setoffset <nome> <Y>\"));")
    
    # Logic
    new_cmd = """
        if (args[0].equalsIgnoreCase("setoffset") && args.length == 3) {
            String nome = args[1];
            Crate crate = plugin.getCrateManager().getCrate(nome);
            if (crate == null) {
                sender.sendMessage(mm.deserialize("<red>Caixa não encontrada."));
                return true;
            }
            try {
                float y = Float.parseFloat(args[2].replace(",", "."));
                crate.setCustomOffsetY(y);
                plugin.getCrateManager().saveAll();
                plugin.getHologramManager().despawnCrate(crate);
                plugin.getHologramManager().spawnCrate(crate);
                sender.sendMessage(mm.deserialize("<green>Offset Y da caixa " + nome + " ajustado para " + y));
            } catch (Exception e) {
                sender.sendMessage(mm.deserialize("<red>Valor inválido para Y."));
            }
            return true;
        }
"""
    cmd_code = cmd_code.replace("return true;\n    }\n\n    @Override", new_cmd + "        return true;\n    }\n\n    @Override")
    with open(cmd_file, 'w', encoding='utf-8') as f:
        f.write(cmd_code)
    print("Patched CaixaCommand.java")

# 4. HologramManager.java
holo_file = os.path.join(basedir, "HologramManager.java")
with open(holo_file, 'r', encoding='utf-8') as f:
    holo_code = f.read()
if "crate.getCustomOffsetY()" not in holo_code:
    holo_code = holo_code.replace("Location itemLoc = loc.clone().add(0.5, 1.8, 0.5);", "Location itemLoc = loc.clone().add(0.5, crate.getCustomOffsetY(), 0.5);")
    with open(holo_file, 'w', encoding='utf-8') as f:
        f.write(holo_code)
    print("Patched HologramManager.java")

print("Done")
