# Звіт за групове завдання 13

## Ідея

ШІ допомагає зареєструвати новий пристрій: за фото модель (Ollama через Spring AI) визначає тип пристрою (`LAMP`, `KETTLE`, `AC`, `COFFEE_MACHINE`, `BLINDS` або `UNKNOWN`) і пропонує назву, а користувач створює пристрій звичайним `POST /api/devices`.

Результат аналізу зберігається в таблиці `ai_analyses`: назва файлу, тип контенту, `deviceType`, `suggestedName`, `summary`, прапорець `fallback` і час обробки. Якщо модель недоступна або відповіла некоректно, зберігається резервне значення (`UNKNOWN`, `fallback = true`), а не помилка `500`.

## Ендпоінти

| Метод і адреса | Що робить |
|---|---|
| `POST /api/ai/analyses` (multipart, поле `file`) | аналізує фото й зберігає запис: `201`; порожній файл `400`; не JPEG/PNG (перевіряються `Content-Type` і сигнатура файлу) `415`; без токена `401` |
| `GET /api/ai/analyses?page=0&size=20` | історія сторінками, нові першими |

## Приклади запитів і відповідей

Запити виконано в терміналі VS Code на запущеному застосунку: `.\gradlew.bat :server:bootRun`, профіль за замовчуванням (H2), порт 18080, 5 грудня 2026. Ollama працює локально, vision-модель `gemma3:4b` (3,4 ГБ) завантажено командою `ollama pull gemma3:4b`. Токен отримано через `POST /api/login` (seed-користувач `owner@example.com`) і збережено у `$token`. Жовті рядки з командами виводить демонстраційний скрипт перед виконанням кожного запиту, а відповіді належать реальним запитам до застосунку.

Вхідне зображення `kettle.jpg`: фото електрочайника Philips (суспільне надбання, Wikimedia Commons, [File:Electric_kettle_phillips_white.JPG](https://commons.wikimedia.org/wiki/File:Electric_kettle_phillips_white.JPG)), зменшене до 800 пікселів.

<img src="screenshots/lab13/kettle.jpg" alt="kettle.jpg" width="240">

### Основний сценарій: модель розпізнала фото

![Завантаження фото й історія](screenshots/lab13/01-main-scenario.png)

Модель визначила тип `KETTLE`, запропонувала назву «Електрочайник» і описала фото (`fallback: false`, 5918 мс). Запис потрапив в історію; у ній три записи: два з пробних запусків цього ж екземпляра й поточний.

### Fallback: модель недоступна

Застосунок перезапущено з `OLLAMA_URL=http://localhost:9`, де Ollama немає. Той самий запит із тим самим фото:

![Fallback при недоступній моделі](screenshots/lab13/02-fallback.png)

Відповідь `201`, `deviceType: UNKNOWN`, `fallback: true`, 483 мс. У журналі сервера помилка лише записується (`warn`), HTTP `500` не виникає:

```text
WARN  s.a.i.ImageAnalysisServiceImpl - Аналіз зображення kettle.jpg не вдався, збережено резервне значення
org.springframework.web.client.ResourceAccessException: I/O error on POST request for "http://localhost:9/api/chat": Connection refused
```

### Перевірка формату файлу й доступу

![Перевірка формату та токена](screenshots/lab13/03-validation.png)

Текстовий файл дає `415`; файл `fake.png` містить текст, але надісланий із `type=image/png`, тож відхилено за сигнатурою (`415`); порожній файл дає `400`; запит без токена дає `401`.

### Історія з пагінацією

![Історія з пагінацією](screenshots/lab13/04-pagination.png)

Після двох додаткових завантажень в історії три записи: `size=2` повертає 2 записи (`totalElements: 3`, `totalPages: 2`), `page=1` повертає 1 запис.

## Інтеграційний тест

`AiAnalysisFlowTest` (`@IntegrationTest`, який включає `@SpringBootTest`; `MockMvc`; PostgreSQL у Testcontainers) використовує заглушку `StubChatModel`. Вона оголошена як `@Primary`-бін у звичайній `@Configuration` у `src/test` (`StubChatModelConfiguration`), результат у БД перевіряється через `JdbcClient`.

| Тест | Що перевіряє |
|---|---|
| `upload_ShouldSaveAnalysisRow` | заглушка повертає `LAMP`: `201` і один рядок у `ai_analyses` (`file_name`, `content_type`, `device_type`, `suggested_name`, `fallback = false`, `processing_time_ms >= 0`) |
| `upload_WhenModelFails_ShouldSaveFallback` | заглушка кидає виняток: `201`, `UNKNOWN`, `fallback = true`, тексту винятку у відповіді немає |
| `upload_WhenUnknownDeviceType_ShouldStoreUnknown` | модель повертає тип, якого немає в `DeviceType`: у БД `UNKNOWN` |
| `upload_WhenUnsupportedFormat_ShouldReturn415` | `text/plain` дає `415`, порожній файл `400`, рядків у таблиці немає |
| `history_ShouldPaginate` | три завантаження: `size=2` дає 2 елементи й `totalElements = 3`, `page=1&size=2` дає 1 елемент |
| `upload_WithoutToken_ShouldReturn401` | без токена `401`, рядків немає |

Запуск і результат:

```text
$ .\gradlew.bat :server:test --tests "server.integration.AiAnalysisFlowTest"
BUILD SUCCESSFUL in 25s
```

За звітом Gradle (`TEST-server.integration.AiAnalysisFlowTest.xml`): 6 тестів, 0 помилок, 0 збоїв, 0 пропущених, 14,4 с. Збірка `main` після злиття PR #189 зелена в GitHub Actions: [запуск 47549372654](https://github.com/SpringBt-team/smart-home-system/actions/runs/47549372654).

## Розподіл задач у команді

| Задача | Хто | PR | Що зроблено |
|---|---|---|---|
| 13.1 (#178) | Малій Олександра | #185 | Spring AI (BOM 2.1.0, стартер Ollama), налаштування моделі, `ChatClient` із системним промптом, Record `ImageAnalysisResult`, ліміти multipart |
| 13.2 (#179) | Малій Олександра | #186 | сутність `AiAnalysis`, `AiAnalysisRepository` |
| 13.3 (#180) | Мошенський Олег | #188 | `ImageAnalysisService`: `.media(...)` + `.entity(...)`, fallback, перевірка `deviceType`, час обробки |
| 13.4 (#181) | Забіяка Денис | #187 | `AiAnalysisController` (`POST` із перевіркою формату, `GET` з пагінацією), `AiAnalysisResponse`, обробник `415`, `spring.ai.retry.max-attempts=0` |
| 13.5 (#182) | Олійник Діана | #189 | `StubChatModel`, `StubChatModelConfiguration`, `AiAnalysisFlowTest` (6 тестів) |
| 13.6 (#183) | Малій Олександра | цей PR | перевірка ендпоінтів із моделлю та без неї, цей звіт |
