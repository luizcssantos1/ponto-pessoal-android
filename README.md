# Ponto Pessoal — Android

[![Android CI](https://github.com/luizcssantos1/ponto-pessoal-android/actions/workflows/build.yml/badge.svg)](https://github.com/luizcssantos1/ponto-pessoal-android/actions/workflows/build.yml)

MVP de controle pessoal de jornada, independente do sistema de ponto da empresa. Não registra pontos oficiais e não substitui o sistema do empregador. Sem anúncios, servidor, login ou acesso à internet.

## Funcionalidades

- Quatro batidas por dia: entrada, saída para almoço, retorno e saída. Registro pelo relógio local (com debounce e desfazer) ou edição manual.
- Horas trabalhadas, saldo diário e acumulado dos dias completos, tolerância CLT opcional (até 10 min/dia), previsão de saída após o retorno do almoço e marcação de dias atípicos (Feriado, Folga, Atestado).
- Histórico mensal, registros incompletos, exportação CSV para conferência e backup/restauração completo em JSON.
- Horários de entrada e saída, dias úteis/lembretes e pré-aviso antecipado configuráveis; notificações locais com AlarmManager e ação rápida para o sistema oficial.
- Atalho configurável para o app ou site oficial da empresa (com abertura automática opcional) e indicador "Registrado no oficial" por batida.
- Widget para a tela inicial exibindo rapidamente o próximo horário previsto (retorno do almoço ou saída).
- Almoço sem horário fixo, contagem regressiva e lembrete de retorno calculado pelo registro real de saída.
- Meta inicial de 8h e lembretes de segunda a sexta, 08:30 e 18:00. Intervalo configurável de 1h30. A meta é congelada por dia útil no primeiro registro.
- Armazenamento local em SharedPreferences. Não solicita internet nem localização.

## CI/CD (v0.1.3)

| Workflow | Gatilho | Resultado |
| --- | --- | --- |
| Android - Testes | Manual ou chamada por outro workflow | JUnit, lint, relatórios HTML/XML |
| Android - CI e Build | Push em main/master, PR para main/master, manual | Testes obrigatórios, APK debug em Artifacts |
| Android - Release | Push de tag vX.Y.Z ou manual | Testes obrigatórios, APK release assinado, SHA256 e GitHub Release |

JDK 17, Gradle 8.9, Android SDK 35 e Ubuntu 24.04. Apenas o job de publicação tem permissão contents: write. Não há agendamento periódico.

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

Versão inicial 0.1.3, versionCode 4. Com código na branch principal e secrets cadastrados, abra Actions → Android - Release → Run workflow, selecione main e informe v0.1.3. A pipeline cria a tag após validar e assinar o APK. Alternativamente, crie e envie a tag via Git (git tag v0.1.3; git push origin v0.1.3).

Não crie uma release manualmente com a mesma tag: a pipeline é responsável pela publicação. Em próximas versões, aumente versionCode e versionName em app/build.gradle. Depois do sucesso, baixe o APK em [Releases](https://github.com/luizcssantos1/ponto-pessoal-android/releases). O release contém APK assinado e SHA256SUMS.txt. Atualizações com mesmo ID e chave e versionCode crescente preservam os dados sem desinstalar. O debug não migra automaticamente ao release. CSV não é backup restaurável.

Falhas nos testes ou lint bloqueiam o build. Se faltar assinatura ou a tag não corresponder à versão, a publicação não ocorre.

## Build local

Android Studio, JDK 17, Android SDK 35 e Gradle 8.9. Execute: gradle testDebugUnitTest lintDebug assembleDebug. APK em app/build/outputs/apk/debug/app-debug.apk.

## Limitações e testes

Android mínimo 8.0 (API 26). Jornadas no mesmo dia com quatro batidas. Sem múltiplos intervalos ou jornadas noturnas. O saldo só considera dias completos; dias sem registros não geram débito. Os dias selecionados em Ajustes definem tanto os dias úteis (meta diária e pendência) quanto os lembretes; registros feitos em dias não úteis ou marcados como atípicos (Feriado, Folga, Atestado) têm meta zero e entram como saldo positivo (extra). A tolerância CLT de 10 minutos diários pode ser ativada em Ajustes. CSV serve para conferência externa; para troca de aparelho ou reinstalação, use o backup completo em JSON (exportar/importar). Desinstalar apaga o armazenamento local. Restrições de bateria e notificações podem atrasar avisos; alarmes exatos não garantem entrega. O alarme de retorno é cancelado ao registrar o retorno, editar a saída ou desativar lembretes; se o prazo já passou ao reprogramar, a tela indica atraso, mas o alarme passado não é reenviado.

Testes unitários cobrem jornada, horas extras, horário inválido, registros incompletos, previsão de saída, parcial, virada de dia, dias úteis/atípicos, tolerância CLT, próximo horário do widget, normalização de URL e serialização/validação do backup JSON. Teste manual no aparelho: registro na ordem, edição, exclusão, navegação entre datas, persistência, exportação/importação, atalho oficial, widget, lembretes com tela bloqueada e após reiniciar. Build e lint devem ser confirmados pelo GitHub Actions; notificações e widget precisam de validação no Android.

## Próximas versões

PDF, escala individual por dia da semana, fechamento personalizado, jornadas noturnas e testes instrumentados.

## Licença

MIT.
