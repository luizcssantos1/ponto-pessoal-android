# Ponto Pessoal — Android

**[Manual operacional / Operations handbook](docs/OPERATIONS.md)** — contas, responsabilidades, processos, execução, validação e recuperação.

[![Android CI](https://github.com/luizcssantos1/ponto-pessoal-android/actions/workflows/build.yml/badge.svg)](https://github.com/luizcssantos1/ponto-pessoal-android/actions/workflows/build.yml)

MVP de controle pessoal de jornada, independente do sistema de ponto da empresa. Não registra pontos oficiais e não substitui o sistema do empregador. Sem anúncios, servidor, login ou acesso à internet.

## Funcionalidades

- Quatro batidas por dia: entrada, saída para almoço, retorno e saída. Registro pelo relógio local ou edição manual.
- Horas trabalhadas, saldo diário e acumulado dos dias completos, previsão de saída após o retorno do almoço.
- Histórico mensal, registros incompletos e exportação CSV pelo seletor de arquivos.
- Horários de entrada e saída e dias dos lembretes configuráveis; notificações locais com AlarmManager.
- Almoço sem horário fixo, contagem regressiva e lembrete de retorno calculado pelo registro real de saída.
- Meta inicial de 8h e lembretes de segunda a sexta, 08:30 e 18:00. Intervalo configurável de 1h30. A meta é congelada por dia no primeiro registro.
- Armazenamento local em SharedPreferences. Não solicita internet nem localização.

## Design System

Interface Craft Dark / Emerald / Mobile, baseada no [Precision Design System](https://github.com/luizcssantos1/precision-design-system/tree/88769ca306a3aea355c0af76cfcdfac97915c2de). Recursos Android copiados e fixados localmente (sem dependência externa em runtime), tipografia tabular, cards e controles nativos. Veja [Design integration](docs/design-system.md).

## Modo desenvolvedor (QA local)

Em Ajustes, toque sete vezes seguidas sobre a versão no rodapé. Ative o toggle para revelar os testes de entrada, retorno do almoço e saída. Dispare imediatamente ou agende para cerca de 30 segundos, inclusive para testar com a tela bloqueada. A opção de cancelar remove somente testes. Desativar o toggle oculta o menu e cancela testes pendentes.

As notificações de teste usam o canal real e o mesmo código de entrega, com prefixo [TESTE], IDs distintos e armazenamento separado. Não criam batidas, não alteram o banco de horas nem o agendamento de produção. A tela informa permissões, canal, tipo de alarme e resultado da solicitação; a entrega visual/sonora deve ser confirmada no dispositivo. Alarmes aproximados e políticas de bateria podem atrasar o disparo. Um teste agendado é cancelado ao reiniciar/atualizar. O modo desenvolvedor está disponível na release, desativado por padrão.

## Evolução visual (v0.1.6)

Cabeçalho compacto, navegação com ícones nativos, timeline das quatro batidas, progresso de jornada e intervalo, Bento responsivo, registros compactos e resumo mensal. Calendário e seletor de horário usam contexto pt-BR. Snackbar ocupa espaço próprio, preservando o acesso à lista. Confirmações não bloqueantes: retorno pelo menos 15 minutos antes do intervalo configurado, saída com menos de metade da meta diária ou jornada zerada. O horário é capturado no toque e só gravado após confirmação; cancelar não altera os dados. Edições de retorno/saída também verificam essas condições. Nenhuma mudança no cálculo de horas nem no modo dev.

## Calendário de feriados (v0.1.7)

Perfil inicial nacional + Maringá/PR, com exceções por data, consulta anual e calendário offline. Dias sem expediente têm meta zero; lembretes de entrada/saída são omitidos. Metas existentes são preservadas. Veja [fontes, regras e limitações](docs/holidays.md).

## Lançamentos de folga (v0.1.8)

Em Ajustes > Calendário de trabalho, selecione uma data e "Folga com lançamento no dia seguinte". A meta é zero; o lembrete de entrada/saída real é omitido. O aviso específico ocorre no dia seguinte (inclusive fim de semana/feriado), no horário de entrada configurado, e volta uma vez por dia enquanto houver pendências. O cartão Hoje permite confirmar após registrar no sistema da empresa. Ajustes > Lançamentos de folga lista agendadas, pendentes, atrasadas e lançadas; permite reabrir uma confirmação. Folgas sem lançamento, feriados e fins de semana normais não criam tarefas. Folgas antigas da versão anterior não são convertidas automaticamente: selecione a data novamente se precisar do aviso. A notificação depende do toggle de lembretes, permissões e canal "Lançamentos de folga"; alarmes podem atrasar. Sem comunicação com a empresa, sem registro automático e sem alteração de batidas ou assinatura.

## Refinamento visual e QA (v0.1.9)

Bento alinhado, progresso contrastante, timeline conectada, Ajustes por categorias, feedback tátil após batida salva. Modo dev oculto por sete toques na versão (Ajustes ou Sobre), com teste imediato ou em 30s de lançamento de folga pelo canal real e ID isolado. Veja [QA](docs/qa-v019.md).

## Polimentos e correções (v0.1.10)

Previsão de saída após meia-noite com indicação de dia adicional (somente previsão; batidas continuam no mesmo dia). Snackbar e histórico com concordância correta. Diálogos de retorno antecipado e jornada curta mostram tempo restante calculado pelo horário proposto, sem alterar limiares de confirmação. TimePicker mantém tema escuro, 24h e português, com Salvar/Cancelar/Excluir. Folgas separadas em agendadas, a lançar e lançadas; banco de horas explicita saldo total de jornadas completas. Veja [QA v0.1.10](docs/qa-v0110.md).

## Preparação Google Play (v0.2.0)

API 36, edge-to-edge com insets, ícone adaptativo, backup JSON local e calendário configurável. Instalações existentes preservam Maringá; novas começam com Brasil. Outras localidades: datas fixas anuais da empresa e exceções móveis manuais. Backup JSON sem criptografia, restauração após validação e confirmação.
- [Guia de publicação e assinatura](docs/google-play.md)
- [Guia de teste fechado](docs/testadores.md)
- [Ficha da loja](store/listing-pt-BR.md)
- [Política de privacidade](site/privacy.html)
- CI gera APK debug, valida AAB sem assinatura e executa testes instrumentados API 36.
- AAB assinado usa workflow manual e quatro secrets PLAY_UPLOAD_* independentes. Não envia à Play automaticamente.

## CI/CD (v0.2.0)

| Workflow | Gatilho | Resultado |
| --- | --- | --- |
| Android - Testes | Manual ou chamada por outro workflow | JUnit, lint, relatórios HTML/XML |
| Android - CI e Build | Push em main/master, PR para main/master, manual | Testes obrigatórios, APK debug em Artifacts |
| Android - Release | Push de tag vX.Y.Z ou manual | Testes obrigatórios, APK release assinado, SHA256 e GitHub Release |

JDK 17, Gradle 8.11.1, Android SDK 36 e Ubuntu 24.04. Apenas o job de publicação tem permissão contents: write. Não há agendamento periódico.

### Primeiro build

Abra [Actions](https://github.com/luizcssantos1/ponto-pessoal-android/actions) → Android - CI e Build → Run workflow (se não tiver iniciado automaticamente). Após sucesso, baixe Ponto-Pessoal-debug-N em Artifacts, extraia o ZIP e abra app-debug.apk. O APK debug tem ID br.com.pontopessoal.debug, separado do release. O certificado debug pode mudar entre runners; use apenas para validação, não para guardar registros reais.

### Configurar assinatura estável (uma única vez)

Em um computador com JDK 17, execute **bash scripts/criar-chave.sh**. Ele solicita senhas e cria a chave na pasta privada $HOME/.ponto-pessoal-signing. No GitHub, abra Settings → Secrets and variables → Actions → New repository secret e adicione:

| Secret | Valor |
| --- | --- |
| ANDROID_KEYSTORE_BASE64 | Conteúdo de keystore.base64 |
| ANDROID_KEYSTORE_PASSWORD | Senha do keystore |
| ANDROID_KEY_ALIAS | ponto-pessoal |
| ANDROID_KEY_PASSWORD | Senha da chave |

Não compartilhe as senhas ou a chave nem envie esses arquivos ao repositório. Guarde backup seguro do JKS e das senhas. Reutilize a mesma chave em todas as versões release: perder a chave impede atualizar o app existente normalmente. Revise o código antes de publicar e proteja as tags.

### Publicar uma release

Versão atual 0.2.0, versionCode 12. Com código na branch principal e secrets cadastrados, abra Actions → Android - Release → Run workflow, selecione main e informe v0.2.0. A pipeline cria a tag após validar e assinar o APK. Alternativamente, crie e envie a tag via Git (git tag v0.2.0; git push origin v0.2.0).

Não crie uma release manualmente com a mesma tag: a pipeline é responsável pela publicação. Em próximas versões, aumente versionCode e versionName em app/build.gradle. Depois do sucesso, baixe o APK em [Releases](https://github.com/luizcssantos1/ponto-pessoal-android/releases). O release contém APK assinado e SHA256SUMS.txt. Atualizações com mesmo ID e chave e versionCode crescente preservam os dados sem desinstalar. O debug não migra automaticamente ao release. CSV não é backup restaurável.

Falhas nos testes ou lint bloqueiam o build. Se faltar assinatura ou a tag não corresponder à versão, a publicação não ocorre.

## Build local

Android Studio, JDK 17, Android SDK 36 e Gradle 8.11.1. Execute: gradle testDebugUnitTest lintDebug assembleDebug. APK em app/build/outputs/apk/debug/app-debug.apk.

## Limitações e testes

Android mínimo 8.0 (API 26). Jornadas no mesmo dia com quatro batidas. Sem múltiplos intervalos, férias ou tolerâncias. Feriados nacionais e de Maringá são configuráveis. O saldo só considera dias completos; dias sem registros não geram débito. Os dias selecionados em Ajustes, feriados e exceções definem os dias úteis (meta diária e lembretes), preservando a meta de datas registradas; registros feitos em dias não úteis têm meta zero e entram como saldo positivo (extra). CSV serve para conferência externa; backup JSON permite restauração. Desinstalar apaga o armazenamento local. Restrições de bateria e notificações podem atrasar avisos; alarmes exatos não garantem entrega. O alarme de retorno é cancelado ao registrar o retorno, editar a saída ou desativar lembretes; se o prazo já passou ao reprogramar, a tela indica atraso, mas o alarme passado não é reenviado.

Testes unitários cobrem jornada, horas extras, horário inválido, registros incompletos, previsão de saída, parcial e virada de dia. Teste manual no aparelho: registro na ordem, edição, exclusão, navegação entre datas, persistência, exportação, lembretes com tela bloqueada e após reiniciar. Build e lint devem ser confirmados pelo GitHub Actions; notificações precisam de validação no Android.

## Próximas versões

Widget, PDF, escala individual por dia da semana, faltas/feriados, fechamento personalizado, jornadas noturnas e testes instrumentados.

## Licença

MIT.
