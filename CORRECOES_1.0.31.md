# PSDK 1.0.31 — correções

1. **Caixas / rotate e scale**
   - `rotation_y` e `display_scale` agora são persistidos na tabela `crates`.
   - Migração automática para bancos existentes.
   - `/caixa rotate <nome> <angulo>` salva no banco.
   - `/caixa scale <nome> <escala>` salva no banco (0.1 a 10).
   - Transformações salvas são reaplicadas ao carregar/reiniciar o servidor.

2. **Death messages / cores**
   - Corrigida a mistura de cores causada por prefixos do LuckPerms/PlaceholderAPI.
   - `death-messages.yml` aceita MiniMessage e cores legadas.
   - Novas opções: `MESSAGES.PREFIX`, `MESSAGES.TEXT-COLOR`, `MESSAGES.PLAYER-COLOR` e `MESSAGES.KILLER-COLOR`.
   - Em `death-messages.yml` antigo, as novas chaves são adicionadas e salvas automaticamente para ficarem editáveis no arquivo.

3. **Cores de clans**
   - Cores padrão e cores desbloqueadas passam a ser registradas corretamente para o clan.
   - Cor desbloqueada por membro fica disponível ao clan.
   - Ao sair um membro, a cor só é removida se nenhum outro membro ainda possuir aquele desbloqueio.
   - Tags encerram a formatação com reset para a cor não vazar para o restante da mensagem.

4. **GUIs / páginas de clan**
   - Membros, solicitações, convites, clans públicos, cores, permissões e mercado tiveram paginação revisada.
   - Páginas são limitadas ao intervalo válido para não abrir página vazia/quebrada.
   - Índices de clique agora consideram a página atual.
   - Edição de permissões guarda UUID/página no holder em vez de extrair informações do título do inventário.
   - Baú do clan continua usando suas páginas próprias com trava anti-dupe.

5. **Flags / explosões**
   - Com `EXPLOSIONS=false`, blocos protegidos são removidos da lista de destruição de TNT e outras explosões.
   - A explosão não é cancelada: dano e knockback em entidades/jogadores continuam.
   - A proteção de blocos é aplicada mesmo para OP e para quem possua bypass de região.

6. **Tutorial/configs**
   - O `/tutorial` agora monta o menu diretamente de `menu.yml -> TUTORIAL-MENU`.
   - Configs antigas recebem em memória as chaves padrão que estiverem faltando, sem sobrescrever valores editados.
   - Isso evita itens/mensagens novos simplesmente não aparecerem porque o arquivo existente é de uma versão anterior.
