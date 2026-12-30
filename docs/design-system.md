# LCS Cloud Design System — integração Android

- **Origem da identidade:** `https://lcsclouds.com.br` (LCS Cloud — QA & Automação).
- **Modos suportados:** **Seguir sistema** (padrão), **Claro — Papel LCS Cloud** (`#F7F6EF`) e **Escuro — Petróleo** (`#132D3B` / `#173A49`), selecionáveis em *Ajustes → Aparência* (`ThemeMode` + preferência local `theme_mode`, fora do `BackupCodec` para preservar 100% de compatibilidade com backups schema 1).
- **Recursos locais:**
  - `app/src/main/res/values/lcs_colors.xml` — paleta completa de alto contraste (WCAG AA+) para modo claro e modo escuro.
  - `app/src/main/res/values/lcs_dimens.xml` — espaçamentos, raios técnicos (`8dp` em botões, `12dp` em cards) e alvos de toque (`48dp`).
  - `app/src/main/res/values/styles.xml` e `values-night/styles.xml` — `AppThemeLight`, `AppThemeDark` e temas nativos de `AlertDialog`, `TimePickerDialog` e `DatePickerDialog` sem AppCompat.
  - Ícone adaptativo (`ic_launcher_foreground.xml`, `mipmap-anydpi-v26/v33`) e ícone de notificação (`ic_clock.xml`) na paleta petróleo `#132D3B`, menta `#B8ECDB` e ponteiros lima `#D4EB73`.
- **Hierarquia visual e controles:**
  - **CTA primário:** verde-lima `#D4EB73` com texto petróleo `#132D3B` em negrito e borda `1dp`.
  - **Botões secundários (*outline*):** fundo transparente com borda `1dp` nítida (`#132D3B` no claro, `#93C5BA` no escuro), ripple e foco nativos.
  - **Cards:** fundo sólido (`#FFFFFF` no claro, `#173A49` no escuro), borda `1dp` (`#CBD6D1` / `#2E5A64`), *kickers* em caixa alta espaçada e métricas em `Typeface.MONOSPACE` com `tnum`.
  - **Arquitetura modular:** `ThemeMode`, `AppPalette`, `UiKit`, `DayScreen`, `HistoryScreen`, `SettingsScreen` e `CalendarDialogs`, mantendo `MainActivity` focada em ciclo de vida, estado e permissões.
- **Compatibilidade preservada:** `Hours`, `Store` (chaves existentes), `BackupCodec` (schema 1), `HolidayCalendar`, `LeavePolicy`, `DevNotifications`, `PlayReadinessTest`, `applicationId` e assinatura permanecem intactos.

## Histórico de evolução visual
- `v0.1.4`–`v0.2.0`: Precision Design System (`Craft Dark / Emerald / Mobile`), bento responsivo, barra inferior de `64dp` com ícones vetoriais locais `ui_*.xml`, timeline e barras de progresso.
- **Migração LCS Cloud (26/12/2026):** substituição dos tokens fixos escuros pela identidade oficial da LCS Cloud com suporte completo a Claro (Papel), Escuro (Petróleo) e Sistema, além da modularização da `MainActivity`.

## QA manual antes da release
- [ ] Instalar debug em aparelho Android e validar os três modos em *Ajustes → Aparência* (`Seguir sistema`, `Claro`, `Escuro`).
- [ ] Conferir barras de status/navegação (*edge-to-edge* API 35/36) e ícones claros/escuros em ambos os temas.
- [ ] Testar navegação *Hoje / Histórico / Ajustes*, relógio, contagem regressiva/atraso, saldos positivo/negativo/zero e estados vazios.
- [ ] Validar botões primário (lima) e secundários (*outline*), editar/excluir, snackbar *Desfazer*, diálogos de hora/data/calendário em modo claro e modo escuro.
- [ ] Conferir contraste real, foco, TalkBack, escala de fonte (`fontScale`), telas estreitas e rotação (preservando aba/subseção atual).
- [ ] Atualizar sobre instalação anterior sem desinstalar e conferir preservação de registros, feriados e restauração JSON.
- [ ] Não considerar o CI unitário/lint como teste visual ou instrumental completo.
