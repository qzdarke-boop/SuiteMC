# PSDK 1.0.52

## /stats compacto

- O `/stats` agora ocupa no máximo 7 linhas de chat.
- Removidas todas as linhas em branco e os blocos verticais grandes.
- Combate ficou em uma única linha: Level, Kills e Mortes.
- Economia ficou em uma única linha: Coins e Tokens.
- Progresso ficou em duas linhas: texto + barra percentual.
- Coins usam `#37FF00` e tokens usam `#FFCF00`, seguindo `/coins` e `/tokens`.
- O nome/prefixo do jogador continua usando LuckPerms/PlaceholderAPI quando disponível.
- Adventure/MiniMessage foi removido do `StatsCommand`; as mensagens usam texto legacy/hex compatível.
- Nenhum outro sistema foi alterado nesta versão.
