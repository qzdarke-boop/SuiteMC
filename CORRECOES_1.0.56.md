# PSDK 1.0.56

## Arena reset

- Corrigido reset que parecia infinito em arenas grandes.
- O reset não percorre mais milhões de blocos AIR na main thread.
- Blocos colocados por jogadores e operadores são removidos primeiro.
- Depois, somente blocos não-AIR do snapshot são restaurados.
- Blocos originais quebrados por OP continuam sendo restaurados, pois pertencem ao snapshot não-AIR.
- Adicionado log de progresso a cada ~5 segundos enquanto o reset estiver trabalhando.
- Mantido streaming com fila limitada e proteção de jaulas.
- Mantidas as correções da 1.0.55 para evitar reset concorrendo com /arena save.
