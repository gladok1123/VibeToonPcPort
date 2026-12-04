# Спринт 3 — JVM domain и MVP-слой приложения: старт

База исходников `e867fff6bcaee70bb2a4154490edb2aa1a6537d2`; на момент проверки исходная `arena/c8a12f61-vibetoon-app` = `3dd6f283fea7c5cfab63a7842e094fbcc8a2bc87`. Выбран вариант A: три последующих коммита не переносим, риск позднего объединения 6–12 ч остаётся открытым и не финансирован. Общий согласованный S3 — 42–68 ч, не пересчитывается; оценки по отдельным строкам ниже в аудите не выделены, поэтому не выдумываются. Условные fallback-часы требуют отдельного разрешения.

## Сверка плана с репозиторием

| Направление | Опора сейчас / новая работа | Зависимости и критерий | План Б |
|---|---|---|---|
| JVM domain (первый срез) | Раньше Android `domain/` в порте [NOT FOUND]. Добавлен общий JVM-модуль `:domain`, два исходных файла времени/частоты и тесты; это не перенос всех 322 исходных файлов. | Kotlin/JVM 17, чистые тесты и явное разрешение зависимостей. Исходный `domain` использует в некоторых местах coroutines и `nativebridge.LayerInfo`/`LayerKind`; не считать весь пакет компилируемым по одному срезу. | Переносить зависимости по небольшим проверенным срезам; дополнительные условные часы — отдельно владельцу. |
| S3-03 архив / repository | Частично: отдельный Desktop лексический фильтр имён и test-only характеристика исходного `BackupMath`. Desktop архивный importer/repository [NOT FOUND]; filesystem безопасность не реализована. | JVM model/ProjectJson/BackupMath и Desktop I/O; проверять один nested архив, 4 KiB marker, лимиты, отказы, безопасность и cleanup на успехе/ошибке/отмене, Windows Unicode/блокировки. | Отложить архивный импорт до безопасного Desktop repository; прямое открытие PSD preview не заменяет импорт проекта. |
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

## S3-03: проверка имён архива и скелет состояния

Проверены исходные `BackupMath.safePath`, оба метода распаковки `ProjectArchive`, поиск `locateRoot`/`nestedArchive` и staging/cleanup Android repository из e867. Для воспроизводимой характеристики побайтовый исходный `BackupMath.kt` помещён **только в test source set** (Git blob `4f371b49cf3255a00dee0a66cece685e02c5d9a3`): тест фиксирует, что исходник снимает начальный `/` и пропускает drive/UNC-подобные строки после нормализации; он не применяется продуктовым Desktop-кодом. Это отличие контракта, а не изменение Android поведения.

Новый `DesktopArchivePath.normalize` — отдельный JVM лексический фильтр имён записей будущего Desktop ZIP-импорта: принимает относительные Unicode-пути и нормализует `\\` в `/`; отклоняет абсолютные/UNC/device/drive/ADS пути, `.`/`..`, пустые компоненты, недопустимые Windows символы и управляющие символы, непарные суррогаты, завершающие пробелы/точки, зарезервированные device names, длинные компоненты/имена. Для записи каталога допускается один завершающий разделитель только при `directory=true`. Это намеренно более строгая политика, некоторые допустимые на иных ОС имена будут отклонены; она не меняет `BackupMath` и не обеспечивает безопасности распаковки сама по себе.

Тесты охватывают Unicode/emoji, обычные обратные слеши, начальные слеши, UNC, device, drive-relative/absolute, traversal, пустые/некорректные компоненты, Windows device aliases, ADS/недопустимые символы и лимиты. **Символические ссылки, junction/reparse points, TOCTOU, коллизии имён без учёта регистра/Unicode, zip bomb, запись в staging и очистка не реализованы и не проверены.** Не подключать этот фильтр к распаковке как единственную защиту. S3-03 остаётся частичным: Desktop repository/archive importer, nested ZIP, marker/depth/ambiguity, безопасная файловая операция, лимиты и cleanup при ошибках/отмене — [NOT FOUND].

`ProjectSelection` — только JVM in-memory скелет: проект, неизменяемый снимок списка id/имён, выбор/очистка и закрытое состояние; проверки пустого id, дублей и неизвестного слоя. Нет файлового repository, native handle ownership, асинхронности, отмены, сохранения или Compose binding; это не MVP ViewModel и не интеграция слоя. `foreign/*` не переносился, UI/ассеты/лицензии не менялись.

Локально Kotlin 2.0.21/JRE17 собрал новые исходники, шесть тестовых методов новых классов прошли через standalone runner с `kotlin.test` (не Gradle/JUnit). Результат Windows CI приведён ниже. Бюджет S3 42–68 ч не пересчитан; план Б — оставить импорт недоступным до реализации атомарной безопасной работы с файлами и проверки Windows, дополнительные fallback-часы отдельно согласовать с владельцем. Старые S1/S2 ограничения, физическая приёмка и i18n parity остаются открыты.


### Windows CI для проверки путей и состояния

[47318191620](https://github.com/wsplrt/VibeToonPcPort/actions/runs/47318191620) для `c14f364f6c5b7a88ceae99339d3b95b8d70498fb` — success. Повторный [47319666704](https://github.com/wsplrt/VibeToonPcPort/actions/runs/47319666704) для `390691f17ae6640b457c7a1787bc58dfac1f3c2d` — success с включённым журналом тестов: 11 методов `:domain:test` PASSED, в том числе 1 сравнение оригинального `BackupMath` и Desktop, 3 path-policy, 2 selection-state и 5 прежних FrameRates/TimeFormat. `:desktop:test`, native build, CTest, PSD JNI 60 слоёв, PSD host drawFrame и Compose process smoke также завершились успешно. Проверка путей здесь лексическая на Windows JVM, не извлечение ZIP и не проверка реальной Windows filesystem, reparse points или race safety. CI выполняется на Microsoft Basic Render Driver/D3D11 и не заменяет физический GPU/DPI или ручную приёмку.
