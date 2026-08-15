# PSDK 1.0.62 — correção do reset dentro da Jaula

- Corrige o VerifyError introduzido na 1.0.61.
- O CageManager não é mais alterado por patch binário bruto.
- O método shouldPreserveDuringReset foi regenerado com ASM e StackMapTable recalculada.
- Durante /arena reset, somente os blocos da casca temporária da Jaula são preservados.
- Minérios, chão e demais blocos no interior da Jaula seguem o reset normal.
- Restante do plugin permanece igual à 1.0.61.
