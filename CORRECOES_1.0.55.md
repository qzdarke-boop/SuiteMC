# PSDK 1.0.55 — Arena reset + SQLite lock

- `/arena reset` não concorre mais com `/arena save`; se o save estiver rodando, o reset fica enfileirado.
- Corrigido reset que podia ficar sem restaurar a arena após falha/lock no SQLite.
- O reset não anuncia mais sucesso se o snapshot não foi lido por completo.
- Leitura do reset repete SQLITE_BUSY/SQLITE_LOCKED antes de iniciar o streaming.
- `Bukkit.createBlockData` agora roda apenas na main thread durante reset.
- `/arena save`: commit a cada 25.000 blocos e batch de 10.000, liberando o write-lock com frequência.
- CombatSave periódico grava de forma assíncrona e possui retry para SQLITE_BUSY/LOCKED.
- Conexões SQLite assíncronas usam busy_timeout de 30 segundos.
