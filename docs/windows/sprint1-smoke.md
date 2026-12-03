# Спринт 1 — состояние и происхождение исходников

Дата: 2026-12-03. Исходный аудит: `hochykvasik/VibeToon_app`, ветка `arena/c8a12f61-vibetoon-app`, зафиксированная ревизия `e867fff6bcaee70bb2a4154490edb2aa1a6537d2`. Эта ревизия перенесена частично: `app/src/main/cpp/{render,common,jni,psd,third_party}`, `app/src/test/cpp/PaintBackupPolicyTest.cpp` и Gradle wrapper. Android CMake сохранён в ветке после Windows `return()`; это не подтверждение, что в этом репозитории Android-приложение собирается: Kotlin/Gradle Android-проект не перенесён.

В исходном репозитории не обнаружен корневой LICENSE, GitHub API сообщает `license: null`. Пользователь поручил перенос, но документального подтверждения прав и условий распространения исходного приложения нет; получить его у владельца до распространения. Лицензия стороннего PSD SDK сохранена по пути `app/src/main/cpp/third_party/psd_sdk/LICENSE`. Проверка всех компонентов и лицензий ещё не проведена.

S0-11: Windows EGL 1.5 и `Google Inc. (Microsoft)` фактически подтверждены (предыдущий job ошибочно красный из-за проверки vendor); итог исправленного workflow см. в `s0-11-angle-smoke.md` и GitHub Actions.

## Статус S1

- S1-01: Windows renderer-only CMake, manifest, Compose Desktop scaffold подготовлены; Windows-сборка и открытие окна ожидают проверки.
- S1-02: JNI `ping` и отдельный Java smoke подготовлены; проверка на Windows ожидается. Наличие исходников не является доказательством загрузки DLL.
- S1-03: не реализован и не проверен standalone HWND / D3D11 / треугольник. Физические GPU недоступны в данном окружении.
- S1-04: фактические renderer sources с `PaintBackupPolicy.h` и C++ policy test перенесены; Windows-компиляция и `initGL` ещё не подтверждены. `kCopyFrag` лениво создаётся при кисти и не проверяется компиляцией C++; требуется GL-проверка в S5.
- S1-05: окно содержит только текст JNI smoke; ANGLE/Compose интеграция ещё не реализована.
- S1-06: кадр настоящего Renderer в Compose не реализован и не проверен; **основной результат спринта не достигнут**.

Workflow `.github/workflows/sprint1-native.yml` проверяет manifest, Windows native build, CTest policy, headless JNI ping и Gradle assemble; визуальные проверки, чистая машина и физические GPU остаются ручными и не подменяются CI. Сборка ещё не запускалась на момент создания файла. `vibetoon_native.dll`, libEGL.dll и libGLESv2.dll — ожидаемые имена, фактический полный dependency/лицензионный список не установлен.
