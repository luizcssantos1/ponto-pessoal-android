# Guia de teste fechado — Ponto Pessoal 0.2.0

Instale pelo link oficial do teste após aceitar o convite. Use dados fictícios; não envie CSV/JSON, horários reais ou informações pessoais para issues públicos. Mantenha inscrição durante o período solicitado.

| ID | Cenário | Resultado esperado |
|---|---|---|
| CT01 | Android 8+; Android 15/16 gestos e 3 botões | Conteúdo sem sobreposição de barras |
| CT02 | Registrar quatro batidas, editar, desfazer | Horas e saldo corretos; cancelar não altera |
| CT03 | Retorno antecipado, saída curta, previsão noturna | Alertas informativos; previsão +1 dia |
| CT04 | Backup JSON, alterar registros e restaurar | Restaura batidas, metas, folgas e configurações |
| CT05 | Cancelar ou selecionar JSON inválido | Nenhuma alteração de registros |
| CT06 | Localidade, feriado anual e exceção | Meta zero em folga; metas anteriores preservadas |
| CT07 | Folga com lançamento, confirmar/reabrir | Aviso dia seguinte; estado correto |
| CT08 | Permitir/negar notificações e alarmes | Sem crash; fallback aproximado |
| CT09 | Modo dev, testes imediatos e 30s | 4 tipos [TESTE]; sem dados reais alterados |
| CT10 | Reinício, bloqueio, economia de bateria | Reagendamento e comportamento documentado |
| CT11 | Fonte grande, rotação, TalkBack, teclado | Controles legíveis, foco e barras |
| CT12 | Atualização assinada sem desinstalar | Dados e modo dev preservados |
| CT13 | Política de privacidade interna e URL | Texto offline e página pública acessível |
| CT14 | CSV e backup via provedor local | Sem acesso amplo a arquivos |

Relato de defeito: título, versão, modelo, Android, pré-condições, passos, esperado/obtido, evidência anonimizada, frequência e severidade. Use GitHub Issues ou canal privado. Confirme entrega de notificações; testes automatizados não simulam todas as restrições de bateria.
