# Локальная сборка Pixzel и Arc в IntelliJ IDEA

## Координаты и набор модулей

Существующая структура уже соответствует выбранной архитектуре. Все шесть модулей импортируются обычным Gradle settings как независимые проекты одного Pixzel. Никаких внешних composite build или исходников Arc внутри Pixzel.

| Модуль | Назначение | Публикуется |
| --- | --- | --- |
| pixzel-core | Публичные UI-контракты | Да |
| pixzel-common | Runtime, DSL и стандартные компоненты | Да |
| pixzel-arc | Адаптация публичного Arc API | Да |
| pixzel-test | Независимые тестовые host/backend | Нет |
| pixzel-samples | Пользовательские компоненты и примеры | Нет |
| pixzel-demo | Пример приложения и проверочные сценарии | Нет |

Group остаётся **pixzel.engine**; локальная версия всех проектов — **0.1.0-layout-SNAPSHOT**. Публикации Arc выбираются из группы **arc.engine**, строго **1.0-layout-SNAPSHOT**. Уже существующие пакеты pixzel.* в опубликованных модулях не переименованы. Только внутренний пакет sample у двух файлов примера перенесён в pixzel.samples, с соответствующими import в demo. Старых координат su.arial здесь не было.

## 1. Подготовить инструменты и локальные артефакты Arc

Используется Kotlin 2.4.21, проверенный Gradle wrapper 9.9.4 и JDK 25 для компиляции/исполнения модулей приложения. Arc desktop bytecode имеет major version 69 — Gradle JVM на 21 сам по себе не может заменить application toolchain JDK 25. Convention plugins работают внутри Gradle daemon, как у Arc; Detekt можно запускать из Gradle JVM 21.

Сначала в отдельном актуальном Arc layout checkout опубликуйте в Maven local все нужные библиотеки с общей версией 1.0-layout-SNAPSHOT. Пользовательская копия Arc остаётся отдельной.

```powershell
$arcTasks = @(
    ':arc-annotations:publishToMavenLocal'
    ':arc-core:publishToMavenLocal'
    ':arc-common:publishToMavenLocal'
    ':arc-glfw:publishToMavenLocal'
    ':arc-egl-common:publishToMavenLocal'
    ':arc-sdl:publishToMavenLocal'
    ':arc-opengl:publishToMavenLocal'
    ':arc-vulkan:publishToMavenLocal'
    ':arc-extensions:arc-font:arc-font-core:publishToMavenLocal'
    ':arc-extensions:arc-font:arc-font-native:publishToMavenLocal'
    ':arc-extensions:arc-input:arc-input-core:publishToMavenLocal'
    ':arc-extensions:arc-input:arc-input-common:publishToMavenLocal'
)
.\gradlew.bat "-PpublishingVersion=1.0-layout-SNAPSHOT" @arcTasks
```

Список из 12 задач соответствует Arc local-maven_ru.md на 5c73abad. Не заменяйте его общей задачей publishToMavenLocal для всего Arc: точная версия явно выбирает локальный desktop/Wasm профиль и исключает ненужные платформы, а полный набор проектов содержит отдельные backend задачи. Если вы используете отдельный локальный Maven каталог для тестирования, передавайте стандартный системный параметр -Dmaven.repo.local в обеих сборках одинаково:

```powershell
$repo = 'E:\LocalMaven'
# В отдельном Arc checkout
.\gradlew.bat "-Dmaven.repo.local=$repo" "-PpublishingVersion=1.0-layout-SNAPSHOT" @arcTasks
# В Pixzel checkout
.\gradlew.bat "-Dmaven.repo.local=$repo" verifyArcResolution
```

Это пример пути, не настройка репозитория в проекте. По умолчанию Gradle использует обычный Maven local (включая Maven settings). Arc группа эксклюзивна для выбранного локального репозитория, так что отсутствие exact local artifact не приводит к загрузке старого Arc из удалённого репозитория. Gradle/Maven metadata сохраняет desktop variants. Остальные зависимости используют прежние внешние репозитории и локальный Gradle cache.

## 2. Открыть Pixzel

1. IntelliJ IDEA → Open → корневая папка Pixzel с settings.gradle.kts.
2. Импортировать как Gradle project, использовать checked-in wrapper. Установить Gradle JVM 21 и доступный JDK 25 в Java toolchains / Project SDK. При необходимости указать JAVA_HOME_25_X64 на установленный JDK 25; Gradle не скачивает JDK автоматически.
3. Если используется отдельный Maven local, задайте тот же -Dmaven.repo.local в Gradle VM options IntelliJ IDEA или передайте его в командной строке Gradle. По умолчанию не нужны local.properties, arc.dir или includeBuild чужого проекта.
4. После синхронизации должны быть видны все шесть модулей. Проверьте:

```powershell
.\gradlew.bat verifyLayout verifyBoundaries verifyCodeStyle
.\gradlew.bat :pixzel-core:check :pixzel-common:check :pixzel-test:check :pixzel-samples:check
.\gradlew.bat verifyArcResolution :pixzel-arc:build :pixzel-demo:build
```

verifyArcResolution проверяет реальный resolved graph всех Arc consumer classpath: точная выбранная версия, Maven components, никаких включённых проектов Arc. До завершения независимой QA-проверки новые команды не означают, что сборка уже успешно прошла.

## 3. Практическое использование

Публикация Pixzel в тот же Maven local:

```powershell
.\gradlew.bat publishToMavenLocal
```

После публикации получаются pixzel.engine:pixzel-core:0.1.0-layout-SNAPSHOT, pixzel.engine:pixzel-common:0.1.0-layout-SNAPSHOT и pixzel.engine:pixzel-arc:0.1.0-layout-SNAPSHOT с исходниками, metadata и POM. Все intermodule dependencies используют ту же root-версию. Не нужны GitHub Token, Reposilite или сетевой publish.

Проверка UI: независимый software preview и реальное Arc showcase — разные задачи.

```powershell
.\gradlew.bat :pixzel-demo:preview
.\gradlew.bat :pixzel-demo:run
# Только на подходящей машине после независимой проверки backend:
.\gradlew.bat :pixzel-demo:graphicsChecks :pixzel-demo:vulkanChecks :pixzel-demo:inputChecks
```

Software preview не доказывает нативный render или качество шрифтов. OpenGL/Vulkan выбирает существующее приложение через публичный API Arc; зависимости LWJGL не объявляются в Pixzel. Не запускайте аппаратные проверки на неподходящем профиле.

## 4. Удалённая публикация

Существующие GitHub Packages и Reposilite сохранены в едином convention plugin. Обычная локальная сборка не создаёт remote publishing repositories; обычные push/PR запускают только непубликующую проверку. Удалённая публикация доступна только через явный manual workflow dispatch или отдельно авторизованные именованные задачи с -PpublishRemote=true, exact publishingVersion и каналом snapshots/releases. Нужно также явно выбрать -ParcRepositoryMode=remote, существующую удалённую arcVersion и arcRepositoryChannel. Локальный layout snapshot не публикуется удалённо.

В ручном workflow выберите target: github, reposilite или both. В CLI используйте ровно задачу publishAllPublicationsToGitHubPackagesRepository или publishAllPublicationsToReposiliteRepository: для both указывайте обе. Обычная aggregate publish запрещена даже при publishRemote=true. Конвенция проверяет запрошенные задачи до регистрации репозиториев и запрашивает credentials только для явно выбранного назначения. Параметры Arc и версия Pixzel задаются явно; проверку и локальную сборку запускайте отдельной командой без publishRemote.

GitHub Packages использует GITHUB_TOKEN (CI packages:write), GITHUB_ACTOR либо переданные свойства gpr.user/gpr.key. Reposilite использует REPOSILITE_USERNAME, REPOSILITE_TOKEN либо reposilite.user/reposilite.token и фиксированный канал https://repo.arial.su/snapshots или /releases. Для публикации только в GitHub секреты Reposilite не нужны, и наоборот. В коде нет секретов. Manual workflow проверяет совпадение запрошенной версии/канала с существующим tag и branch, затем проверяет exact remote Arc graph. Публикация этой локальной миграции не запускалась.

## Что сохранено

Все шесть имён модулей, group pixzel.engine, API пакеты pixzel.* и собственный build-logic остаются. Убраны только неиспользуемые LWJGL dependency aliases/helper, которыми приложение могло бы обходить Arc, и исправлены JUnit conventions в модулях с реальными тестами. Старые build pins и неверные инструкции про sibling Arc composite заменены. Исторические результаты JDK 21/Gradle 9.6.1 и архивы предыдущих проверок остаются отдельным свидетельством исходной версии, не результатом этой миграции.
