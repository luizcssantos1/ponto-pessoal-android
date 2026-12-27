# Manual operacional — Ponto Pessoal Android

Revisão: 26/12/2026. Fonte: README e documentação versionada consultados nesta data. Esta é uma referência operacional, não atestado de execução ao vivo. Confira HEAD, permissões e última CI antes de agir. Não inclua valores de secrets, chaves, dados de clientes ou logs sensíveis no Git.

## Identidades e chaves
| Identidade | Finalidade |
|---|---|
| Usuário Android | Controle pessoal offline, não ponto oficial; sem login, servidor, Internet ou anúncios |
| Mantenedor | Código, versionName/versionCode, testes, assinatura e política |
| GitHub Actions | Teste, lint, APK debug, APK release assinado e AAB manual |
| Desenvolvedor Play Console | Cadastro, ficha, assinatura Play, testes interno/fechado e revisão de produção |
| ANDROID_KEYSTORE_* | Assinatura original APK; nunca regenerar sem plano de migração |
| PLAY_UPLOAD_KEYSTORE_BASE64, PLAY_UPLOAD_KEYSTORE_PASSWORD, PLAY_UPLOAD_KEY_ALIAS, PLAY_UPLOAD_KEY_PASSWORD | Chave de upload AAB independente; não é chave de assinatura entregue pelo Play |

Custódia em local confiável e secrets restritos, não Git. Não enviar chave privada ao chat. Guia [google-play](google-play.md) distingue assinatura existente, PEPK e upload; não presumir publicação aprovada.

## Processos
| ID | Objetivo | Como / ambiente | Evidência |
|---|---|---|---|
| PP-01 | Uso diário | Android, quatro batidas, histórico, ajuste meta e intervalo | Saldo de jornadas completas, previsão, não registro oficial |
| PP-02 | Lembretes/folgas | Ajustes > Calendário de trabalho / Lançamentos de folga; autorizar notificações e alarme conforme aparelho | Notificações reais e confirmação manual, não registra na empresa |
| PP-03 | QA local | Ajustes/Sobre, sete toques versão, modo dev, teste imediato ou 30s, prefixo [TESTE] | Confirmação visual no aparelho, sem gravar batidas |
| PP-04 | Backup/restauração | Exportar JSON privado via seletor, guardar fora do app; restaurar após validação/confirmação | Conferir dados; JSON sem criptografia; restauração substitui dados |
| PP-05 | Build/testes | JDK17, Gradle 8.11.1, API36, em checkout Android: gradle testDebugUnitTest lintDebug assembleDebug; Actions Android - CI e Build/Android - Testes | APK debug, JUnit/lint, instrumentados API36; validar aparelho |
| PP-06 | Release APK | Android - Release manual/tag vX.Y.Z após testes, preservar chave original | APK assinado, SHA256, GitHub Release |
| PP-07 | AAB Play | Android - Google Play AAB manual main; segredos PLAY_UPLOAD_*; seguir google-play.md | AAB, certificado público, hashes; upload manual |
| PP-08 | Política/loja | Workflow Política de privacidade (Pages opt-in); ficha store/listing-pt-BR.md; Play Console revisão manual | URL pública, classificação/declaração dados revisadas, teste fechado e autorização produção |
| PP-09 | Design | Tokens locais LCS Cloud (`lcs_colors.xml`, `lcs_dimens.xml`, Claro Papel / Escuro Petróleo / Sistema); `docs/design-system.md`. Alterado em 26/12/2026 com autorização do mantenedor; rollback via revert da PR preservando dados/assinatura | Unit tests (`ThemeModeTest`), lint e QA manual em ambos os temas |

Antes de atualizar, backup JSON e validar assinatura no APK com apksigner verify --print-certs. Não desinstalar para testar upgrade. Se certificado divergir, não force atualização; seguir guia e recuperar backup em instalação compatível. Alarmes podem atrasar por bateria; validar permissões/canal. Preservar dados, versão e assinatura em rollback; não substituir tags. Requisitos Play mudam: confirmar console atual, não assumir aprovação. Consulte testadores.md, holidays.md e QA versionadas. Nenhuma submissão Play realizada nesta documentação.

## Continuidade
Antes de modificar um processo, leia README, AGENTS/skill se presentes e o código/workflow correspondente. Em cada alteração, atualizar este manual, documentos específicos e histórico: ID, por quê, executor/conta, ambiente, pré-requisitos, comando, resultado esperado, custo, autorização, falha/rollback e evidência datada. Não inventar estados; diferenciar implementado, testado, publicado e planejado. Sem mudanças de runtime nesta documentação.
