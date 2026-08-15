# PSDK 1.0.49

## Bounty — compatibilidade Paper 26.2

- Corrigido `NoSuchMethodError` ao executar `/bounty`.
- A causa era a compilação contra a assinatura antiga:
  `Player.openInventory(Inventory) -> void`.
- No Paper 26.2 a assinatura usada é:
  `Player.openInventory(Inventory) -> InventoryView`.
- `BountyCommand` e `BountyGUIListener` foram recompilados com a assinatura correta,
  incluindo abertura inicial, confirmação, paginação, filtro e atualização.
- O `pom.xml` agora aponta para `paper-api:26.2.build.92-stable`.
- `plugin.yml` atualizado para `api-version: '26.2'`.

As demais alterações da 1.0.48 foram mantidas.
