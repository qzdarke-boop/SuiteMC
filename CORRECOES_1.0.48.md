# PSDK 1.0.48

- Corrigido `/bounty` que podia falhar no Paper 26.2 por incompatibilidade Adventure/MiniMessage.
- Removidas referências diretas a Kyori/Adventure de todo o pacote `com.psdk.bounty`.
- GUI principal, confirmação e mensagens usam API legacy Bukkit compatível.
- Mantido GUI de 54 slots, 45 cabeças, paginação, filtro e atualizar.
- Adicionada garantia defensiva da coluna `bounties.updated_at` para bancos antigos.
