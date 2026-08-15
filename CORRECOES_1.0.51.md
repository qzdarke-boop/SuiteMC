# PSDK 1.0.51

## Mensagens /coins e /tokens

- `/coins`: `&7Seus coins &#37FF00${coins}`
- `/coins <player>`: `&#37FF00${coins} &7Coins de &#FF0000{player}`
- `/tokens`: `&7Seus tokens &#FFCF00⬤{tokens}`
- Removido MiniMessage/Adventure de `CoinsCommand` e `TokensCommand` para evitar incompatibilidade ABI no Paper 26.2.
- Consulta `/tokens <player>` não foi alterada nesta etapa.
