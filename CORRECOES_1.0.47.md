# PSDK 1.0.47 — Polimento do Bounty

- /bounty redesenhado para GUI de 54 slots.
- Slots 0-44: cabeças dos jogadores (45 por página).
- Slot 45: voltar (red stained glass pane).
- Slot 48: filtro com Mais recente / Valor maior / Valor menor; seleção em #FF9100.
- Slot 50: atualizar (bell) com instrução de /bounty add.
- Slot 53: próximo (lime stained glass pane).
- Sons: page turn na paginação, UI click no filtro e pling no refresh.
- Cabeças usam o PlayerProfile online quando disponível, com fallback para OfflinePlayer, melhorando compatibilidade com skins Java/Bedrock.
- Adicionada coluna updated_at em bounties para o filtro Mais recente persistir após restart.
