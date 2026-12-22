# Publicação Google Play — v0.2.0

- API 36, minSdk 26, AGP 8.10.1, Gradle 8.11.1, JDK 17. Versão 0.2.0 / versionCode 12. Confirme disponibilidade de br.com.pontopessoal na Play Console.
- Android - Release continua usando ANDROID_KEYSTORE_* originais para o APK distribuído via GitHub. Não regenere nem compartilhe a chave.
- Na primeira configuração do Play App Signing, escolha importar a chave de assinatura existente, seguindo o fluxo PEPK e chave pública fornecidos pela sua Play Console. Compare SHA-256 do certificado de assinatura do Play com o certificado do APK atual (apksigner verify --print-certs). Se não for possível usar a mesma chave, a atualização direta não funcionará: faça backup JSON antes de reinstalar.
- Crie chave de upload independente em computador de confiança: keytool -genkeypair -keystore play-upload.jks -storetype JKS -alias play-upload -keyalg RSA -keysize 2048 -validity 10000. Nunca incluir no Git. Exporte somente certificado público: keytool -exportcert -rfc -keystore play-upload.jks -alias play-upload -file upload-certificate.pem. Registre-o na Play Console.
- Configure quatro secrets PLAY_UPLOAD_KEYSTORE_BASE64 (Base64 do JKS inteiro), PLAY_UPLOAD_KEYSTORE_PASSWORD, PLAY_UPLOAD_KEY_ALIAS, PLAY_UPLOAD_KEY_PASSWORD. Workflow Android - Google Play AAB é manual em main, deriva versão do Gradle, assina com chave de upload, verifica e gera certificado público e checksums. Não envia automaticamente à loja. A validação definitiva ocorre no Play Console.
- A chave de upload não é a chave de assinatura distribuída. Não substituir tags, não baixar chaves privadas em logs.

## Play Console
1. Criar conta, pagar taxa única e verificar identidade/dispositivo conforme solicitado. Criar aplicativo gratuito, pt-BR, ID existente.
2. GitHub Settings > Pages: selecionar GitHub Actions e executar Política de privacidade. Conferir URL pública sem login, e link interno.
3. Preencher ficha a partir de store/listing-pt-BR.md, nome do desenvolvedor, e-mail de contato, imagens e classificação. Revisar App access (sem login), ads (não), público e segurança de dados.
4. O app não tem INTERNET, analytics, ads ou conta. Dados ficam locais; arquivos são exportados por escolha explícita. Declaração de não coleta/compartilhamento deve ser confirmada na versão final e no formulário. SCHEDULE_EXACT_ALARM é autorização opcional, não USE_EXACT_ALARM. POST_NOTIFICATIONS e RECEIVE_BOOT_COMPLETED suportam lembretes.
5. Enviar AAB ao teste interno; comparar certificado final, instalar sobre APK anterior e testar preservação de dados (backup antes). Não desinstalar para testar atualização.
6. Nova conta pessoal sujeita ao requisito: teste fechado com pelo menos 12 inscritos continuamente por 14 dias, colher feedback e solicitar acesso à produção; aprovação não automática.
7. Revisar pre-launch report, estabilidade, compatibilidade Android 8–16, política e feedback. Liberar Brasil quando aprovado.

## Limitações
Perfil automático municipal Maringá; outras cidades: datas fixas anuais e exceções por data. Sem catálogo legal completo ou atualização automática. Backup sem criptografia substitui dados após validação e confirmação; validar no aparelho. Jornada noturna real fora do escopo.

## Referências oficiais
- https://support.google.com/googleplay/android-developer/answer/11926878
- https://developer.android.com/build/releases/agp-8-10-0-release-notes
- https://developer.android.com/develop/ui/views/layout/edge-to-edge
- https://support.google.com/googleplay/android-developer/answer/9842756
- https://support.google.com/googleplay/android-developer/answer/14151465
- https://support.google.com/googleplay/android-developer/answer/10787469
- https://support.google.com/googleplay/android-developer/answer/16558241
