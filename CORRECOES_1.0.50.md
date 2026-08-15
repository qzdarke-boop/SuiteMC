# PSDK 1.0.50

## Bounty — correção completa dos cliques no Paper 26.2

- Corrigido `NoSuchMethodError` em `InventoryClickEvent#getWhoClicked()`.
- A versão 1.0.49 esperava retorno `Object`; a assinatura correta retorna `HumanEntity`.
- Mantida a assinatura correta de `Player#openInventory(Inventory) -> InventoryView`.
- Troca de página, filtro e atualização agora reabrem o GUI no próximo tick.
- Fechamentos do menu de confirmação também são agendados para o próximo tick.
- Isso evita abrir/fechar inventários diretamente dentro de `InventoryClickEvent`.
- Somente `BountyGUIListener` foi recompilado no JAR, minimizando regressões.
- Layout, skins/cabeças, banco, valores, filtros e demais sistemas do PSDK foram mantidos.
