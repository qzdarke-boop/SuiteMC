# PSDK 1.0.54 — /arena save otimizado

- `/arena save` não fica mais preso a 8.000 blocos por tick.
- Scanner adaptativo com orçamento de ~30 ms/tick e teto de 100.000 blocos/tick.
- `BlockData#getAsString()` é cacheado por estado de bloco; estados repetidos são serializados uma única vez.
- A fila agora usa lotes de 4.096 blocos em vez de criar um objeto por bloco, reduzindo GC em arenas grandes.
- SQLite usa batches de 50.000 e commit a cada 250.000 blocos (antes: commit a cada 10.000).
- O novo snapshot é escrito em `arena_blocks_next` sem PRIMARY KEY durante o bulk insert.
- O snapshot antigo fica preservado durante todo o salvamento e só é trocado no final.
- Se o save falhar, o snapshot anterior continua válido.
- A troca final da tabela e dos metadados ocorre em uma transação curta.
- Mantém streaming e RAM limitada; não carrega a arena inteira em memória.
