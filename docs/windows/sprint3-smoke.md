# Спринт 3 — JVM domain и MVP-слой приложения: старт

База исходников `e867fff6bcaee70bb2a4154490edb2aa1a6537d2`; на момент проверки исходная `arena/c8a12f61-vibetoon-app` = `3dd6f283fea7c5cfab63a7842e094fbcc8a2bc87`. Выбран вариант A: три последующих коммита не переносим, риск позднего объединения 6–12 ч остаётся открытым и не финансирован. Общий согласованный S3 — 42–68 ч, не пересчитывается; оценки по отдельным строкам ниже в аудите не выделены, поэтому не выдумываются. Условные fallback-часы требуют отдельного разрешения.

## Сверка плана с репозиторием

| Направление | Опора сейчас / новая работа | Зависимости и критерий | План Б |
|---|---|---|---|
| JVM domain (первый срез) | Раньше Android `domain/` в порте [NOT FOUND]. Добавлен общий JVM-модуль `:domain`, два исходных файла времени/частоты и тесты; это не перенос всех 322 исходных файлов. | Kotlin/JVM 17, чистые тесты и явное разрешение зависимостей. Исходный `domain` использует в некоторых местах coroutines и `nativebridge.LayerInfo`/`LayerKind`; не считать весь пакет компилируемым по одному срезу. | Переносить зависимости по небольшим проверенным срезам; дополнительные условные часы — отдельно владельцу. |
| S3-03 архив / repository | Реализации в порте [NOT FOUND]. Исходные `ProjectArchive`, `BackupMath`, Android `ProjectRepository` исследованы по закреплённому e867; они ещё не перенесены. | JVM model/ProjectJson/BackupMath и Desktop I/O; проверять один nested архив, 4 KiB marker, лимиты, отказы, безопасность и cleanup на успехе/ошибке/отмене, Windows Unicode/блокировки. | Отложить архивный импорт до безопасного Desktop repository; прямое открытие PSD preview не заменяет импорт проекта. |
| S3-05 MVP ViewModel | Полный Android `MainViewModel` [NOT FOUND] в порте. Есть изолированный PSD JNI и host preview как техническая опора, но нет project state, списка/выбора слоёв в UI, save, отмены и полного lifecycle. | Явный MVP-срез: open/close, список/выбор, host, отмена, сохранение доступного состояния, ошибки; проверить сценарии и ownership. Brush отказ и `ready`→AUTO playback — контракт для S5, не реализация S3. | Ограничить прототип текущим preview и явно отмечать незакрытые операции; не объявлять полным портом. |
| i18n / общий DTO | Исходные Android I18nTable и ресурсы [NOT FOUND] здесь; Desktop `LayerInfo` есть, но общий DTO с Android и Android R8/minified release не доказаны. | Desktop ключи и parity для RU/EN/JA/ZH, включая пять строк e867, без Android R; общий DTO без @Keep, Android keep rule и независимые JNI/R8 проверки. | До отдельной интеграции использовать только уже существующие сообщения прототипа и не заявлять parity. |

`foreign/*` (8 файлов на исходной базе) не включён автоматически в MVP. Нужная диагностика либо выбирается точечно, либо зависимости и объём отдельно обосновываются. Не утверждаем, что 301 Kotlin test-файл upstream или все его тесты покрывают Windows-рефакторинг.

## Выявленные риски S3-03 до переноса

`ProjectArchive` в e867 зависит не только от Java I/O: `BackupMath`, `ProjectData`, `ProjectJson`, `ProjectMath`, `MiniJson`, `FontKeys`, `MediaKind` и `FrameRates`. Исходный Android repository использует staging, `-n`, fallback и cleanup; Desktop-эквивалента нет. Проверка `BackupMath.safePath` нормализует обратный слеш и **снимает начальные `/`**, а не отказывает абсолютному имени; Windows drive/UNC, зарезервированные имена, коллизии и выход через ссылки не проверялись. В `locateRoot` быстрые ветки и рекурсия единственного дочернего каталога предшествуют ограниченному поиску; это нельзя автоматически объявить общим ограничением глубины/уникальности. Это находки чтения исходников, а не готовый exploit или протестированный Desktop-код. До реализации нужны явно заданные и проверенные безопасные правила, включая ограничение распаковки и очистку частично созданных каталогов; не выдавать копирование исходного helper за их доказательство.

## Сделано в этом шаге

- `domain/src/main/kotlin/com/vibetoon/domain/anim/FrameRates.kt` и `TimeFormat.kt` скопированы побайтово из e867 (Git blob соответственно `154619a3340ca3745ed0f1f9ea0c4c90e1254360` и `f14e8437f58d0aa2788ce0f2ba1b32c9c35d659e`); второй содержит `TimelineZoom`. Перенос не означает реализацию timeline/playback/export.
- Добавлены отдельный JVM module и зависимость Desktop от него, пять тестовых методов с выбранными проверками частоты из исходного `FrameRatesTest` и дополнительными проверками TimeFormat. Тесты не включают интеграцию GIF encoder, PlaybackMath, ExportMath или ProjectJson.
- Локально Kotlin compiler 2.0.21 и JRE 17 собрали два файла; пять тестовых методов прошли через отдельный standalone runner с `kotlin.test` (это не Gradle/JUnit). `PaintBackupPolicyTest` собран и прошёл через Linux g++ C++17, не GL-тест. Результат Gradle/JVM и Windows CI приведён ниже.
- Новых UI-элементов, ассетов, лицензий или токенов нет. S2-06 остаётся только изолированным preview, без композиции PSD; CI с Microsoft Basic Render Driver не приравнивается к физическому GPU.

Остались S2 `LayerRecord.has_alpha`, инструментальное профилирование утечек, полный Android API / R8 minified / все 57 вызовов RenderNative; S1 физические NVIDIA/AMD/Intel Iris Xe, DPI 100/150/200%, ручное закрытие и 30 минут RAM/VRAM; S5 физическое перо Windows Ink. См. `sprint2-smoke.md`.


## Результат Windows CI

[47314025075](https://github.com/wsplrt/VibeToonPcPort/actions/runs/47314025075), проверенный кодовый commit `6ba62797b04caaecdcbec90cef16cc830a7bef34`: **success**. Выполнились `:domain:compileKotlin`, `:domain:compileTestKotlin` и `:domain:test` (не NO-SOURCE), `:desktop:assemble`, `:desktop:test`, native build, CTest, PSD JNI 60 слоёв, PSD host pixel/alpha/isolation smoke и прежние Compose smoke. Проверено на Windows CI с Microsoft Basic Render Driver, не на физическом GPU; запуск не проверяет Android/R8, полный domain, repository/import, ViewModel, i18n или физическую приёмку. Локальный standalone Kotlin runner и Linux native policy test описаны выше отдельно от CI.

Номера и критерии остальных S3-задач, кроме явно указанных в `audit-e867fff6.md` S3-03/S3-05 и описанных направлений domain/i18n/DTO, в имеющемся аудите явно не приведены — [NOT FOUND]; не назначаем им вымышленные номера или отдельные часы. Дальнейший перенос должен следовать согласованному MVP-срезу, а не считаться полностью выполненным по этим двум JVM-файлам.
