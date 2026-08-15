# PSDK 1.0.53

- Corrigido `api-version` de 26.2 para 1.21.11.
- O PSDK volta a carregar no servidor Paper 1.21.11.
- Corrigida race condition no `PlayerDataManager`: kills e mortes não são mais ignoradas se ocorrerem enquanto os dados do jogador ainda estão carregando após o join.
- O carregamento assíncrono não sobrescreve mais dados já modificados no cache.
- Mantido o `/stats` compacto de 7 linhas da 1.0.52.
