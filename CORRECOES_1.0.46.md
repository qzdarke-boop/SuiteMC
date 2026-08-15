# PSDK 1.0.46

- Jaula: tratamento genérico de qualquer bloco com colisão parcial.
- A detecção usa a VoxelShape real do bloco: somente colisão 1x1x1 é considerada bloco inteiro.
- Blocos parciais da casca/piso são substituídos temporariamente por vidro vermelho e restaurados com o BlockData original.
- Substitui a lista manual de Slab/Stairs/TrapDoor e cobre automaticamente outros formatos parciais.
