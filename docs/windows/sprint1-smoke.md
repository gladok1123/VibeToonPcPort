# Спринт 1 — состояние и происхождение исходников

Дата: 2026-12-03. Исходный аудит: `hochykvasik/VibeToon_app`, ветка `arena/c8a12f61-vibetoon-app`, зафиксированная ревизия `e867fff6bcaee70bb2a4154490edb2aa1a6537d2`. Эта ревизия перенесена частично: `app/src/main/cpp/{render,common,jni,psd,third_party}`, `app/src/test/cpp/PaintBackupPolicyTest.cpp` и Gradle wrapper. Android CMake сохранён в ветке после Windows `return()`; это не подтверждение, что в этом репозитории Android-приложение собирается: Kotlin/Gradle Android-проект не перенесён.

Оба участника письменно подтвердили VibeToon Joint License 1.0; одинаковый подтверждённый текст `LICENSE` из PR мобильного приложения добавлен локально. На момент обновления PR #11 ещё не объединён. Лицензия стороннего PSD SDK сохранена по пути `app/src/main/cpp/third_party/psd_sdk/LICENSE`. Проверка всех компонентов и лицензий ещё не проведена.

S0-11: Windows EGL 1.5 и `Google Inc. (Microsoft)` подтверждены; исправленный [workflow 47089102796](https://github.com/gladok1123/VibeToonPcPort/actions/runs/47089102796) зелёный. Физический GPU и ES-контекст не проверены.

## Статус S1

- S1-01: Windows renderer-only CMake, manifest, Compose Desktop scaffold подготовлены; Windows-сборка и открытие окна ожидают проверки.
- S1-02: JNI `ping` и отдельный Java smoke подготовлены; проверка на Windows ожидается. Наличие исходников не является доказательством загрузки DLL.
- S1-03: подготовлен standalone HWND / D3D11 / ES3 прототип с треугольником и resize (`angle_window_smoke`); он ещё не собран и не проверен. Физические GPU недоступны в данном окружении.
- S1-04: фактические renderer sources с `PaintBackupPolicy.h` и C++ policy test перенесены; Windows-компиляция и `initGL` ещё не подтверждены. `kCopyFrag` лениво создаётся при кисти и не проверяется компиляцией C++; требуется GL-проверка в S5.
- S1-05: окно содержит только текст JNI smoke; ANGLE/Compose интеграция ещё не реализована.
- S1-06: кадр настоящего Renderer в Compose не реализован и не проверен; **основной результат спринта не достигнут**.

Workflow `.github/workflows/sprint1-native.yml` проверяет manifest, Windows native build, CTest policy, headless JNI ping и Gradle assemble; визуальные проверки, чистая машина и физические GPU остаются ручными и не подменяются CI. Первый запуск: https://github.com/gladok1123/VibeToonPcPort/actions/runs/47090823725 (исходный commit `64c6a2d`); завершился ошибкой на `FindJNI.cmake`: `Invalid character escape '\h'` при обработке Windows-пути JAVA_HOME. В workflow и CMake добавлена нормализация пути; повторная проверка ещё не завершена. Этот запуск не включает более поздний `angle_window_smoke`. `vibetoon_native.dll`, libEGL.dll и libGLESv2.dll — ожидаемые имена, фактический полный dependency/лицензионный список не установлен.

Локальная проверка policy: `g++ -std=c++17 -Wall -Wextra -I app/src/main/cpp app/src/test/cpp/PaintBackupPolicyTest.cpp -o /tmp/vt-paint-policy-s1 && /tmp/vt-paint-policy-s1` → `PaintBackupPolicyTest OK`; это Linux, не Windows CTest.

## Эксперимент host и Compose (2026-12-03)

Добавлены `desktop/DesktopGlHost.{h,cpp}` и JNI host в `DesktopBridge.cpp`: единый поток-владелец EGL, D3D11 ES3 pbuffer, `Renderer::initGL`, редакторский `drawFrame`, затем чтение framebuffer 0 (`glReadPixels`), вертикальный flip и ARGB для Swing/Compose. Экспортный `captureFrame` не используется; `drawFrame` false не считается ошибкой. Resize пересоздаёт pbuffer, viewport следует размеру в физических пикселях; размер документа фиксирован 1024×768. Превью ограничено 4096×4096, copy/readback непрерывный с ограничением частоты и не является оценкой производительности. При закрытии GL удаляется на том же потоке. `RendererPreview.kt` — SwingPanel внутри Compose; z-order, DPI, закрытие и видимость окна требуют Windows GUI проверки.

Windows CI дополнен JNI pbuffer тестом с проверками размеров, непустого изображения, resize, отказа вызова с другого потока и закрытия. До выполнения теста реализации не считаются подтверждёнными. Даже при зелёном CI останутся открытыми отображение Compose и проверка физических GPU. `kCopyFrag` создаётся во время работы кисти и в эту проверку не входит; проверка физического пера относится к S5, а не S2.

Первый запуск новой проверки [47158365197](https://github.com/wsplrt/VibeToonPcPort/actions/runs/47158365197): CMake configure и native build успешны, CTest 1/1, Java smoke компилируется; JNI ping завершился ошибкой загрузки зависимых DLL (`Can't find dependent libraries`). Pbuffer и Gradle не запускались. Для следующего запуска каталог DLL добавлен в PATH запуска Java; для `:desktop:run` PATH также задаётся Gradle. При запуске вне Gradle каталог ANGLE DLL необходимо включить в PATH процесса.
