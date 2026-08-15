# PSDK 1.0.35

- Corrige falha de inicialização no Paper 1.21.11 causada por incompatibilidade binária do copy-constructor `Vector3f(Vector3f)` do JOML.
- Substitui todas as cópias de `Vector3f` usadas pelo PSDK por construção explícita com `x`, `y` e `z`.
- Mantém as correções anteriores, incluindo jaula sobre slabs e crates.
