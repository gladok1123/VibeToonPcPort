# Спринт 5 — аудит кисти и начальный synthetic pen path

## Аудит закреплённого `e867fff6bcaee70bb2a4154490edb2aa1a6537d2`

Upstream `app/src/main/cpp/render/Paint.cpp` (Git blob `f86353769c0637b778b2f2c875968737d98553b9`) побайтово совпадает с файлом порта. `Renderer.cpp` upstream blob `0b6d99e6f42016ea1fc6676b166c6288f6380efe`, `Renderer.h` blob `61d6434b9d0e7774cb858f88bfd1da11e8a05d10`; в порте есть ранее внесённые Windows host-scoped upload изменения, и в этом шаге добавлен Windows diagnostic accessor. Апстрим и база не менялись.

- `paintBegin` требует существующую текстуру слоя, создаёт dab program/FBO и backup; `paintDabs` запекает штампы из Stroke FBO поверх backup; mode 2 — ластик; `paintEnd(true)` возвращает before/after данные для Undo, `false` восстанавливает backup. Активный прерванный штрих при новом `paintBegin` откатывается. Это аудит кода, не доказательство всех сценариев.
- `kCopyFrag` в `Paint.cpp` использует `texelFetch`; `copyProgram()` лениво компилирует и линкует его при первом shader `paintCopy` из `paintBegin`, **не в `initGL()`**. `paintBegin` сверяет пять точек backup на первых трёх штрихах; при несовпадении переходит на blit, затем в broken. При неудаче компиляции `paintCopy` тоже может использовать blit, поэтому обычный успех штриха не доказывает работу shader. Новый Windows-only diagnostic требует непустой связанный `progCopy_`, успешное сравнение backup и выбранный shader mode.
- Для Android/global upload `uploadPending()` обходит активный слой, `replaceTextureChecked` отклоняет замену активного слоя; `paintTargetValid` проверяет id и размеры перед dab/end и отменяет при несовпадении. Ранее добавленный host upload — другой путь: новый Desktop host запрещает `showLayer` при активном штрихе. Замена/гонки в остальных путях не проверены данным smoke.
- При `initGL()` Renderer сбрасывает id кисти, targets, `progCopy_`, режим/счётчик копии, активность штриха и кэши текстур/масок; это не восстанавливает документ или незавершённый штрих. Фактическая потеря/пересоздание контекста и повторная загрузка не тестировались.

## Начальный контракт

`PenEvent` — JVM/JNI wire с отдельными фазами down/move/up/cancel (0–3), pointer ID, типом pen/mouse/touch и отдельным инструментом brush/eraser, координатами в **пикселях слоя**, нормализованным давлением 0..1, наклоном X/Y в градусах −90..90 и радиусом в пикселях. JVM и C++ отклоняют неверные и не конечные значения. Вызовы должны быть сериализованы на GL owner thread; один активный pointer, несовпадающие ID/type/tool и неправильные фазы отклоняются. Down/move порождают dab, pressure управляет opacity, up commit, cancel rollback; tilt пока передаётся и проверяется, но не влияет на штамп. Нет интерполяции, stroke smoothing, выбора цвета, полноценного Undo, сохранения в PSD или UI подключения кистей. Ошибки GL, включая ошибки, уже прочитанные внутренним `checkGl`, учитываются Windows thread-local счётчиком; до операции старые ошибки отклоняются.

`WM_POINTER`, получение `POINTER_PEN_INFO`, преобразование физические экранные координаты → окно → холст → слой с DPI/камерами, coalesced history, системные отмены/потеря capture, pressure fallback, маппинг флагов eraser/barrel и многоперовые сценарии пока **не реализованы**. Контракт является синтетическим и не включён в Compose UI. Новая работа с GPU идёт только через host-owned контекст и штатный `drawFrame()`, не `captureFrame()`. Текущий preview по-прежнему изолирован и не PSD-композиция.

## Проверка

Добавлены JVM-тесты wire-кодов и границ/NaN. `PenHostSmoke` проверяет JNI validation и последовательности, один brush и eraser, cancel/restore, отказ замены при штрихе и вызова с неверного потока, реальную lazy сборку `kCopyFrag` с успешной проверкой копии и изменения readback от обычного `drawFrame`; внутренних зафиксированных и остаточных GL ошибок не допускает. Windows CI результат указан ниже; synthetic события/ANGLE D3D11 на CI не заменяют физическое перо, реальный GPU, дисплей или DPI. GLSL shader backup check не доказывает визуальное качество и весь спектр GPU/режимов.

Открыто: физическое перо и Windows Ink; замена текстуры во время штриха вне блокированного host пути и реальное пересоздание GL-контекста; визуал SVG/контраст и ручные клики; StagedZip junction/reparse/гонки/ACL/ZIP-бомбы; `LayerRecord.has_alpha`, утечки, Android API/R8 и 57 методов; физические GPU, DPI, ручное закрытие и 30-минутная RAM/VRAM проверка S1; runtime Desktop UI i18n parity. S3 snapshot не дисковая персистенция.


## Результат Windows CI

[47364068216](https://github.com/wsplrt/VibeToonPcPort/actions/runs/47364068216) на `6e652daaeef9038f09e460ace4b2847e51c0bc1e` — **success**. `PenEventTest` (2 теста) и `PenHostSmoke` прошли: связанная программа copy, выбранный shader backup, brush/eraser/cancel и различие пикселей штатного drawFrame, проверки последовательности, потока и host-запрета замены, отсутствие замеченных GL ошибок. Domain/desktop тесты, проверка хешей ресурсов, PSD host и Compose process smokes также прошли. Лог сообщает `ANGLE (Microsoft, Microsoft Basic Render Driver ... Direct3D11 ...)`; принудительный выбор WARP в конфигурации не задаётся, поэтому точный backend не утверждаем. Физическое перо и GPU не проверялись. Эта запись добавлена последующим только документационным коммитом.
