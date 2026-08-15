# PSDK 1.0.57

- Corrigido crash no startup causado por `ArenaManager` compilado com referência incompatível a MiniMessage.
- `ArenaManager` não usa mais Adventure/MiniMessage; mensagens usam String legacy RGB.
- Mantidas as otimizações de save/reset da arena.
- Compilação feita contra a API real `paper-api:1.21.11-R0.1-SNAPSHOT` pelo Maven, sem stubs Bukkit.
- Compatível com `api-version: 1.21.11`.
