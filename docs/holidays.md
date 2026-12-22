# Calendário de trabalho — Maringá/PR

Revisão das fontes: 22/12/2026. Perfil inicial: feriados nacionais e Maringá ativados; pode desativar cada conjunto em Ajustes. O app é um controle pessoal, não uma apuração trabalhista oficial. Verifique o calendário do RH, lotação, acordos coletivos e eventuais decisões posteriores.

- Nacional: nove datas fixas, incluindo 20/11 (Lei 14.759/2023, desde 2024), e Sexta-feira da Paixão (calendário federal anual e tradição local). Corpus Christi é municipal no perfil Maringá. Não há transferência automática para segunda-feira.
- Maringá: 10/05, Corpus Christi (Páscoa +60 dias), 15/08 e Paixão de Cristo (Páscoa -2 dias). A data histórica de 10/05 é mantida conforme medida cautelar parcialmente referendada pelo TJPR, que suspendeu o art. 2º da Lei 5.719/2002, inclusive redações de 2008 e 2026. A situação pode mudar.
- Carnaval, Cinzas, 19/12 e vésperas não são automaticamente folgas. O usuário pode registrar folga ou expediente em qualquer data sem batidas. Pontos facultativos públicos não implicam automaticamente folga privada.
- Ordem de prioridade: meta congelada de data registrada; exceção explícita por data; feriado habilitado; máscara semanal. Meta zero não representa pagamento em dobro. Registro efetivo em dia sem meta continua possível, com saldo pessoal de horas efetivamente registradas.
- Migração: uma vez, preserve a meta efetiva de cada data já registrada segundo a lógica anterior, inclusive meta zero; daqui em diante congele a meta no primeiro registro. Não altere batidas nem os valores efetivos de saldo na migração. Ao apagar todas as batidas, a meta volta a ser calculada pelo calendário. A exceção explícita não altera dias já registrados.
- Alarmes de entrada/saída respeitam a classificação, buscando até 366 dias; alarme de retorno de intervalo realmente iniciado continua funcionando, mesmo numa folga. Modo desenvolvedor permanece independente. Sem rede, sem atualização automática de legislação.
- Teste manual: habilitar/desabilitar calendários, criar exceção de expediente em feriado e folga em dia útil sem batidas, testar meta e saldo, atualizar app mantendo dados, verificar notificação de retorno em dia de folga.

## Referências
- Lei 662/1949 e 10.607/2002: https://www.planalto.gov.br/ccivil_03/leis/l0662.htm
- Lei 14.759/2023: https://www.planalto.gov.br/ccivil_03/_ato2023-2026/2023/lei/l14759.htm
- Calendário federal de 2026: https://www.gov.br/gestao/pt-br/assuntos/noticias/2025/dezembro/confira-o-calendario-oficial-de-feriados-nacionais-e-pontos-facultativos-em-2026/
- Maringá, Lei 512/1967: https://sapl.cmm.pr.gov.br/norma/2292
- Calendário da Justiça Federal (feriados locais): https://www.trf4.jus.br/trf4/controlador.php?acao=calendario_feriados_listar&selOrgao=4
- TJPR, ADI 0049703-68.2026.8.16.0000: https://portal.tjpr.jus.br/jurisprudencia/j/4100000037950451/Ac%C3%B3rd%C3%A3o-0049703-68.2026.8.16.0000
- PR, Lei 18.384/2014: https://www.legislacao.pr.gov.br/legislacao/exibirAto.do?action=iniciarProcesso&codAto=134573
- CLT art. 75-B §7º: https://planalto.gov.br/ccivil_03/decreto-lei/del5452compilado.htm

## v0.2.0
Novas instalações usam Brasil; atualizações mantêm perfil Maringá e preferências existentes. Escolha Brasil, Maringá ou outra localidade informada manualmente. Datas fixas anuais da empresa são mantidas ao trocar localidade; revise-as após mudanças. Exceções móveis continuam por data. Não existe catálogo automático de todos os municípios; valide o calendário com RH. Metas congeladas continuam protegidas.
