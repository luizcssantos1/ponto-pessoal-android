# Precision Design System — integração Android

- Origem: https://github.com/luizcssantos1/precision-design-system/tree/88769ca306a3aea355c0af76cfcdfac97915c2de
- Versão declarada upstream: 0.1.0 (snapshot fixado por SHA, ainda sem tag confirmada).
- Perfil: Craft Dark, Emerald, Mobile.
- Recursos: colors.xml de values-night copiado sem alteração como app/src/main/res/values/precision_colors.xml; dimens.xml como precision_dimens.xml. O app já era fixo escuro; manter os valores escuros como default evita misturar paletas em aparelhos configurados no modo claro, inclusive no splash e nos dialogs. Não há troca de tema nesta versão.
- Os aliases de cores locais servem aos estilos Material nativos, sem AppCompat ou dependência de rede.
- Controles: ripple e foco nativos, mínimos de 48dp, estados selecionado e desabilitado, seleção de dias em duas linhas. Bordas de 1dp, superfícies em camadas, raios e espaçamento do design system. Métricas em monospace, texto em sp, suporte à escala do sistema. Cor semântica complementa sinais de saldo e mensagens.
- A lógica Hours, Store, agendamento, preferências, assinatura e applicationId permanecem inalterados. A versão sobe para 0.1.4 / code 5.

## Atualização
Compare os recursos do SHA fixado com a nova versão, copie os arquivos gerados completos, rode testes e lint e revise visualmente. Não sincronize main automaticamente em runtime.

## QA manual antes da release
- [ ] Instalar debug em aparelho Android, testar navegação Hoje / Histórico / Ajustes e dias da semana.
- [ ] Testar relógio, contagem regressiva/atraso, saldos positivo/negativo/zero, estados vazios.
- [ ] Validar botões, editar/excluir, snackbar Desfazer, diálogos de hora e data, notificações e exportação.
- [ ] Conferir contraste real, foco, TalkBack, escala de fonte, telas estreitas, rotação e tema do sistema claro/escuro.
- [ ] Atualizar release assinada sobre v0.1.3 sem desinstalar, conferir registros existentes.
- [ ] Não considerar o CI unitário/lint como teste visual ou instrumental completo.

## Evolução v0.1.6

Bento responsivo (colunas empilhadas em telas estreitas ou fontes ampliadas), navegação de 64dp com vetores locais, timeline, progresso, ações de edição compactas de 48dp e snackbar fora do ScrollView. O modo dev permanece intacto. Testar locale pt-BR com sistema em inglês, datas e edição, cancelar/confirmar registros atípicos, rotação, fontScale, TalkBack, histórico vazio/completo, e atualização assinada sem desinstalar. Os ícones são vetores locais de traço consistente, sem dependência de biblioteca externa. Testes JVM validam regras puras de apresentação; visual e notificações exigem aparelho.
