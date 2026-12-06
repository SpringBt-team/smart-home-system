# Звіт за 2 групове завдання
- Малій Олександра:
    - Реалізовано контролер сутності User, що дозволяє реєструвати користувача та отримувати профіль за id, та авторизація у TokenController
    - Реалізовано ендпоінт виконання команди на пристрої (`POST /devices/{deviceId}/commands/{commandId}/executions`)
    - Додано валідацію DTO-сутностей, зокрема кастомна валідація аргументів команди проти JSON Schema (бібліотека json-schema-validator)
    - Розширено глобальний обробник помилок (`GlobalExceptionHandler`) — catch-all для 400/404/405/500 та єдиний формат `ProblemDetail`
    - Написано тести взаємодії (MockMvc) для auth, users, executions
- Олійник Діана:
    - Допомога з реалізацією `devices`, DTO-контрактів, написання тестів
- Забіяка Денис:
    - Реалізував REST-ендпоінт `POST /devices` для додавання нового розумного пристрою в систему
    - Створив DTO-контракти (`CreateDeviceRequest`, `DeviceResponse`) на базі Java Records
    - Налаштував Jakarta Validation (`@NotBlank`, `@NotNull`) — перевірка непорожньої назви та відповідності типу enum `DeviceType` (LAMP, KETTLE, AC, COFFEE_MACHINE, BLINDS)
    - Написав тести взаємодії (MockMvc): успішне створення (201 Created + заголовок `Location`) та чотири сценарії валідації (400 Bad Request)
- Мошенський Олег:
    - Реалізував REST-ендпоінт `POST /devices/{deviceId}/commands` для додавання нових команд до пристрою
    - Створив DTO-контракти (`CreateCommandRequest`, `CommandResponse`) на базі Java Records
    - Налаштував Jakarta Validation (`@NotBlank`, `@NotNull`) для перевірки вхідних даних на рівні контролера
    - Написав тести для веб-шару через MockMvc, повністю покривши успішний сценарій (201 Created) та помилки валідації/відсутності ресурсу (400, 404)

# Звіт за 3 групове завдання
- Малій Олександра:
    - Імплементовано сервісний шар для `CommandExecution`: формальна модель переходів станів (`ExecutionStatus`, `transitionTo`, `InvalidStateTransitionException`) та `CommandExecutionServiceImpl`, що оркеструє виконання команди від пошуку до публікації події `CommandExecutedEvent`
    - Визначено контракти для Strategy-патерна (`CommandExecutionStrategy`, `ExecutionOutcome`) та `CommandExecutionRepository`, без прив'язки до конкретних реалізацій
    - Доопрацьовано обробку помилок (`GlobalExceptionHandler`) та документацію (`README.md`)
    - Проведено рев'ю коду команди, знайдено й виправлено кілька структурних неузгодженостей
    - Написано Mockito-тести без підняття Spring-контексту для всього нового функціоналу CommandExecution
- Олійник Діана:
    - Додано інтерфейс `DeviceRepository` з методами `save` та `findById`.
    - Додано клас `DeviceRepositoryImpl`, що використовує `ConcurrentHashMap` для зберігання даних у пам'яті.
    - Реалізовано `DeviceService.create(name, type)` — створює пристрій із новим `id`, `connectionToken` і `createdAt`, зберігає його через репозиторій.
    - Реалізовано `DeviceService.findById(id)` — повертає пристрій або кидає `DeviceNotFoundException`, якщо його не знайдено.
    - Додано модульні тести `DeviceServiceImplTest` (з `DeviceRepository`, замоканим через Mockito):
      - успішне створення пристрою;
      - успішний пошук існуючого пристрою;
      - `DeviceNotFoundException`, якщо пристрою немає.
    - Реалізовано `CommandService.create(deviceId, name, argsSchema, requiredRole)` та `findByDeviceIdAndCommandId(deviceId, commandId)`
    - Додано `CommandRepository` (інтерфейс: `save`, `findById`, `findByDeviceIdAndCommandId`) і `CommandRepositoryImpl` із використанням `ConcurrentHashMap`.
    - Модульні тести `CommandServiceImplTest` (із моками `DeviceService` і `CommandRepository` )
- Забіяка Денис:
	- Реалізовано стратегії виконання команд: окремий клас на кожну команду — `turn_on`, `turn_off`, `set_brightness`, `set_temperature`, `set_mode`, `open`, `close`, `set_position`, зі спільною частиною та валідацією аргументів в `AbstractDeviceCommandStrategy`
	- Виділено транспорт до пристрою в інтерфейс `DeviceClient` і додано мінімальну синхронну in-memory реалізацію `SimulatedDeviceClient`, що тримає стан кожного пристрою окремо
	- Додано `CommandExecutionStrategyResolver` — вибір стратегії з колекції `List<CommandExecutionStrategy>` без `@Qualifier`; використовується `CommandExecutionServiceImpl`
	- Перевірку діапазону `set_temperature` винесено з коду в `argsSchema` команди, що усунуло зрізання дробових значень
	- Написано Mockito-тести на кожну стратегію окремо з мокнутим `DeviceClient`
- Мошенський Олег:
    - Додав окремий пакет server.audit з класом CommandExecutionAuditListener — @component, публічний клас і метод, що слухає CommandExecutedEvent (публічний тип із server.executions) через анотацію @ApplicationModuleListener і пише запис у лог застосунку через SLF4J: id виконання команди та фінальний статус. Модуль audit лише імпортує подію й нічого не знає про внутрішню логіку виконання команди — зв'язок відбувається виключно через подію, без прямої залежності між модулями.
    - Реалізував UserService.register(email, rawPassword, name) та findById(id), а також AuthService.login(email, rawPassword). Додав UserRepository (інтерфейс: save, findById, findByEmail, existsByEmail) і UserRepositoryImpl — мінімальна реалізація на ConcurrentHashMap, без реальної БД. Конструкторна ін'єкція UserRepository в сервіс.
 
# Звіт за 4 групове завдання
- Олег Мошенський:
	- Реалізував CRUD-операції для користувачів та пошук за email/запитом.
	- Додав `DeviceAccessService` і `DeviceAccessController` для надання, відкликання та перегляду доступів до пристроїв.
	- Налаштував H2 та JPA для роботи з базою даних і тестування.
	- Переніс `User` у серверний модуль та створив відповідний JPA Repository.
 	- Додав необхідні винятки та обробку помилок `404` і `409`.
	- Додав та оновив тести для перевірки роботи репозиторіїв, доступів, cascade та `orphanRemoval`.
	-	Вирішив конфлікти під час об'єднання змін із `main` та перевірив збірку проєкту.

- Олійник Діана
  	- Реалізовано DeviceService з методами:
	- Контролер DeviceController з REST‑ендпоінтами для CRUD операцій.
 	- DTO DeviceResponse
	- Додано сутність Device з колекцією accesses (@OneToMany(mappedBy = "device", cascade = ALL, orphanRemoval = true)).
	- DeviceAccess як сторону‑власника
	- DeviceRepository:
 	- DeviceAccessRepository:
	- Написано тест DeviceRepositoryTest 

- Олександра Малій:
    - Перевела `CommandExecution` на JPA-сутність: зв'язки `@ManyToOne(LAZY)` з `Command`, `Device` і `User`, каскадне видалення через `@OnDelete`, аргументи виконання в JSON-колонці, поле `completedAt`
    - Реалізувала `CommandExecutionRepository` на Spring Data: журнал пристрою через `@Query` з `JOIN FETCH` (один SQL-запит замість N+1), журнал гостя та пошук виконання в межах пристрою через `@EntityGraph`
    - Реалізувала CRUD виконань команд: запуск із виконавцем через `X-User-Id`, журнал пристрою з фільтром за користувачем, перегляд, зміна статусу через `PATCH` і видалення; транзакційний сервіс, завдяки якому спрацьовує аудит-лог
    - Написала `@DataJpaTest` для репозиторію (JSON, кількість SQL-запитів, каскади), Mockito- і MockMvc-тести для сервісу та контролера виконань

- Забіяка Денис:
	- Переведено `Command` на JPA-сутність: id генерує Hibernate, унікальна пара `(device_id, name)`, роль зберігається як рядок (`@Enumerated(EnumType.STRING)`)
	- `CommandRepository` переведено на Spring Data: derived-запити `findByDeviceIdOrderByNameAsc`, `findByDeviceIdAndRequiredRoleOrderByNameAsc`, `existsByDeviceIdAndName` та `@Query` `findByDeviceIdAndCommandId` (команда шукається лише в межах свого пристрою); `CommandRepositoryImpl` видалено
	- Реалізовано CRUD команд: `GET /devices/{id}/commands?requiredRole=`, `PUT` і `DELETE /devices/{id}/commands/{commandId}`; 404 для неіснуючого пристрою чи чужої команди, 409 на дублікат назви (включно з одночасними запитами)
	- Оновлено README: таблиця ендпоінтів команд
	- Написано `@DataJpaTest` для репозиторію (сортування, фільтр за роллю, унікальність), Mockito- і MockMvc-тести для сервісу та контролера

# Звіт за 5 групове завдання
- Малій Олександра:
    - Підключила SpringDoc (OpenAPI) до серверного модуля та додала `OpenApiConfig` з описом API (назва, версія, опис, локальний сервер)
    - Задокументувала всі контролери в Swagger UI: групи через `@Tag`, опис кожного ендпоінта через `@Operation`, реальні коди відповідей через `@ApiResponses`, опис параметрів (path-змінні, query-параметри, заголовок `X-User-Id`) і тіл запитів
    - Додала `@Schema` з описом і прикладами (`example`) до всіх DTO-контрактів та перелічила допустимі значення enum-ів
    - Описала помилки єдиною схемою `ProblemDetail` (RFC 9457)
    - Змінила лише анотації й конфігурацію: шляхи, методи, коди та поля API лишились без змін, наявні тести не чіпала
- Олійник Діана:
    - Створила `logback-spring.xml` з `ConsoleAppender` та `RollingFileAppender` (`SizeAndTimeBasedRollingPolicy`): файл `logs/application.log`, архівація старих файлів у `.log.gz`, ліміти за розміром, кількістю днів і загальним обсягом; каталог `logs/` додано до `.gitignore`
    - Реалізувала маскування конфіденційних даних у пакеті `server.logging`: `MaskingMessageConverter` замінює значення полів `password`, `passwordHash`, `token`, `connectionToken` на `***` (формати `ключ=значення`, `ключ: значення` та JSON), підключений у патерні як `%maskedMsg`; звичайний текст, UUID і числа не змінюються
    - Написала тести `MaskingMessageConverterTest` для перевірки маскування
    - Провела аудит блоків `catch` у сервісах (`CommandServiceImpl`, `CommandArgsValidator`) на відсутність проковтнутих винятків; результат наведено в описі PR
- Забіяка Денис:
    - Підготував колекцію Postman `postman/collection.json` (формат v2.1) та оточення `postman/env.json` зі змінними `baseUrl`, `email`, `userId`, `deviceId`, `commandId`, `executionId`
    - Реалізував наскрізний сценарій із 5 кроків: реєстрація користувача, створення пристрою, створення команди, виконання команди, перегляд журналу виконань; ідентифікатори зберігаються між запитами через `pm.environment.set`
    - Додав перевірки статусів і даних відповіді в кожному запиті та генерацію унікального `email` у pre-request скрипті, щоб повторні запуски не давали `409`
    - Налаштував запуск через Newman (`npx newman run collection.json -e env.json`) та додав у `.github/workflows/build.yml` job `api-tests` (після `build`), який збирає й запускає сервіс, чекає на його готовність і виконує колекцію; помилка будь-якої перевірки робить job червоним
- Мошенський Олег:
    - Створив спільний стартер у двох Gradle-модулях: `smarthome-spring-boot-autoconfigure` (код, властивості, `AutoConfiguration.imports`) та порожній `smarthome-spring-boot-starter` (лише залежності); підключив модулі в `settings.gradle` та стартер у `server/build.gradle`
    - Реалізував інтерфейс `NotificationService`, реалізацію за замовчуванням `LoggingNotificationService` (запис у лог через SLF4J) та `NotificationAutoConfiguration`: бін вмикається прапорцем `smarthome.notifications.enabled` (`@ConditionalOnProperty`, `matchIfMissing = true`) і замінюється власним бінем (`@ConditionalOnMissingBean`)
    - Додав типізовані налаштування `NotificationProperties` (Java Record, `@ConfigurationProperties`, `@Validated`, `@NotBlank` для `sender`)
    - Налаштував ієрархію налаштувань і профілі середовищ: базове значення в `application.properties`, перекриття в `application-dev.properties` та `application-prod.properties`
    - Написав тести автоконфігурації через `ApplicationContextRunner`: бін є при `enabled=true`, відсутній при `enabled=false`, є за відсутності властивості, замінюється власним бінем, значення `sender` за замовчуванням

# Звіт за 6 групове завдання
- Малій Олександра:
    - Підготувала розбиття завдання на issues із контрактами між ними та провела рев'ю PR команди: виправила українськими текстами повідомлення про помилки безпеки, усунула конфлікт `JwtValidatorService` у PR фільтра, переспрямувала PR на `main`
    - Реалізувала JWT-сервіси на бібліотеці JJWT: `JwtService` (токен із `subject`, `roles`, `iat`, `exp`, підпис HMAC) і `JwtValidatorService` (перевірка підпису, терміну дії та користувача); секрет береться з `security.jwt.secret` зі змінної оточення `JWT_SECRET`, термін дії 15 хвилин
    - Написала `JwtServiceTest`: валідний токен, підмінений payload, токен із чужим ключем, токен іншого користувача, прострочений токен, занадто короткий секрет
    - Зібрала `SecurityFilterChain`: вимкнений CSRF, CORS, `SessionCreationPolicy.STATELESS`, обробники 401 і 403, відкриті шляхи (`POST /login`, `POST /users`, Swagger, `/v3/api-docs`, H2-консоль), решта запитів лише для автентифікованих; фільтри `JwtAuthenticationFilter` і `JwtLoginFilter` створюються через `new` у ланцюжку; додала бін `AuthenticationManager` та `@EnableMethodSecurity`
    - Виправила `GlobalExceptionHandlerTest` (`addFilters = false`), який зламала безпека
    - Пройшла сценарій перевірки: запит без токена дає 401, вхід повертає токен, запит із `Bearer` дає 200, гість без прав на пристрій отримує 403
- Олійник Діана:
    - Реалізувала `ProblemDetailAuthenticationEntryPoint` (401) та `ProblemDetailAccessDeniedHandler` (403): відповідь `application/problem+json` у UTF-8 з полями `status`, `title`, `detail`, `type`, `timestamp`, `path` на верхньому рівні
    - Додала обробник `AccessDeniedException` у `GlobalExceptionHandler`, щоб відмова від `@PreAuthorize` повертала 403, а не 500
    - Реалізувала `CorsConfig`: дозволений origin `http://localhost:3000`, методи `GET, POST, PUT, DELETE, PATCH, OPTIONS`, заголовки `Authorization` і `Content-Type`, без облікових даних, кеш preflight 1 година
    - Реалізувала `JwtAuthenticationFilter` (`OncePerRequestFilter`): читає токен із заголовка `Authorization: Bearer`, перевіряє його, кладе користувача в `SecurityContextHolder`, а для недійсного токена очищає контекст і повертає 401 через `AuthenticationEntryPoint`
    - Написала `ProblemDetailSecurityHandlersTest` та `JwtAuthenticationFilterTest` (запит без токена, інша схема авторизації, валідний токен, недійсний токен, налаштування CORS)
- Забіяка Денис:
    - Перейшов на Argon2id (`Argon2PasswordEncoder`, залежність BouncyCastle) і додав запис прикладу хешу в лог при старті
    - Зробив `User` реалізацією `UserDetails` (логін це email, глобальних ролей немає) та створив `JpaUserDetailsService`, що шукає користувача через JPA-репозиторій і кидає `UsernameNotFoundException`
    - Реалізував `JwtLoginFilter` на `POST /login`: читає облікові дані з тіла, перевіряє їх через `AuthenticationManager`, повертає `AuthResponse` (`accessToken`, `tokenType`, `expiresIn`), а невдалий вхід віддає як 401 через `AuthenticationEntryPoint`
    - Перейменував ресурс входу з `/tokens` на `/login` у `TokenController` та його тесті
    - Написав `JwtLoginFilterTest`: інші шляхи пропускаються, успішний вхід, неправильний пароль, пошкоджене тіло запиту
- Мошенський Олег:
    - Реалізував `SeedDataLoader` для тестових даних при старті: користувачі owner, guest і stranger, пристрій «Seed Lamp»; гостя додано до пристрою через `DeviceRepository`; повторне засівання пропускається, у лог виводиться id пристрою
    - Реалізував авторизацію по пристрою: `DeviceAccessChecker` (бін `deviceAccessChecker`) з методом `isOwner`, який через `DeviceAccessRepository.existsByDeviceIdAndUser_IdAndRole` перевіряє роль `OWNER` на конкретному пристрої
    - Додав `@PreAuthorize` на створення, зміну й видалення команд та на надання й відкликання доступів: власник дозволений, гість і користувач без доступу отримують 403

# Звіт за 7 групове завдання
Докладний звіт зі знімками сторінок для різних ролей: `reports/Report_Lab7.md`.
- Малій Олександра:
    - Розбила завдання на issues, провела рев'ю та злиття PR команди, розв'язала конфлікт у PR сторінки пристрою
    - Перенесла REST під `/api`, розділила безпеку на три `SecurityFilterChain` (JWT, інструменти, сторінки з формою входу й CSRF), створила модуль `server.web` і `WebExceptionHandler`
    - Зробила лейаути `layout` і `plain`, глобальний `app.css` та версіонування статики за хешем
- Олійник Діана:
    - Реалізувала сторінку входу та сторінки помилок 403, 404 і 5xx
    - Реалізувала сторінку пристрою зі списком команд за роллю та формою «Додати команду» лише для OWNER (валідація, PRG, `@PreAuthorize`), написала `WebPagesTest` і `DevicePageControllerTest`
- Забіяка Денис:
    - Додав у `DeviceService` методи `findAllForUser` і `findRole`
    - Реалізував сторінку «Мої пристрої» та форму додавання пристрою (валідація, PRG) з тестами контролерів
- Мошенський Олег:
    - Написав `WebSecurityTest`: 13 тестів безпеки сторінок на справжньому ланцюгу
    - Підготував знімки сторінок для різних ролей, звіт `reports/Report_Lab7.md` і перелік сторінок у README

# Звіт за 8 групове завдання
Докладний звіт зі структурою тестів за рівнями та знімками браузерних тестів: `reports/Report_Lab8.md`.
- Малій Олександра:
    - Підключила Testcontainers (PostgreSQL у Docker замість H2), створила спільні анотації `@IntegrationTest` та `@E2ETest`, `SeedData` і `reset-data.sql`, перевела наявні `@SpringBootTest` та `@DataJpaTest` на PostgreSQL
    - Відокремила end-to-end тести завданням Gradle `e2eTest`, додала `installPlaywright` і крок встановлення браузера в CI, закріпила воркфлоу на `ubuntu-24.04`
    - Написала браузерні тести Playwright з Page Object (`ThymeleafUiE2EIT`) та звіт `reports/Report_Lab8.md`
- Олійник Діана:
    - Написала інтеграційні CRUD-тести з перевіркою таблиць через `JdbcClient`: `UserCrudTest`, `DeviceCrudTest`, `DeviceAccessCrudTest`, `CommandCrudTest`, `CommandExecutionCrudTest`
- Забіяка Денис:
    - Написав тест ключового сценарію з ролями `DeviceControlFlowTest` і REST end-to-end тест `ApiE2EIT` на `RestTestClient` (PR #135 і #134)

# Звіт за 9 групове завдання
Докладний звіт з архітектурою розгортання, файлами налаштувань і результатами перевірок: `reports/Report_Lab9.md`.
- Малій Олександра:
    - Створила багатостадійний `Dockerfile` (запуск від непривілейованого користувача), `docker-compose.yml` з PostgreSQL, healthcheck і постійними томами, `.env.example` (PR #141)
- Мошенський Олег:
    - Налаштував prod-профіль: PostgreSQL, graceful shutdown, довірені заголовки проксі для HTTPS, захищені cookie (PR #142)
- Олійник Діана:
    - Відкрила доступ через Ngrok, перевірила вхід з телефону через мобільний Інтернет, REST і Newman через публічну адресу, перевірки розгортання та захисту, написала звіт `reports/Report_Lab9.md`
- Забіяка Денис:
    - Закрив у prod запасний JWT-секрет, Swagger, OpenAPI і H2-консоль, написав тест `ProdProfileSecurityTest` (PR #144)

# Звіт за 10 групове завдання
Докладний звіт із запитами, прикладами записів у таблиці `audit_log` і результатами тестів: `reports/Report_Lab10.md`.
- Малій Олександра:
    - Підключила `spring-boot-starter-aspectj`, створила анотацію `@AuditAction` (`action`, `logParameters`) у модулі `common`, щоб не створювати цикл між модулями Modulith (`server.audit` уже залежить від `executions`), додала сутність `AuditLogEntity` (таблиця `audit_log`) і репозиторій Spring Data JPA (PR #151)
    - Реалізувала аспект `AuditLoggingAspect` з порадою `@Around` і `@Order(1)`: фіксує користувача з контексту безпеки (`anonymous`, якщо автентифікації немає), метод, аргументи, результат, наявність винятку і точний час; оригінальний виняток передається далі без змін
    - Винесла запис у окремий бін `AuditLogWriter` з `Propagation.REQUIRES_NEW`, щоб відкат бізнес-транзакції не знищував запис і виклик не став self-invocation; збій запису аудиту лише логується й не підміняє виняток бізнес-методу; `AuditValues` форматує значення (сутності виводяться як `Device(id=…)`) і обрізає їх до довжини колонок (PR #152)
- Олійник Діана:
    - Написала інтеграційні тести успішних операцій аудиту `AuditSuccessTest`: запис `CREATE_DEVICE` з користувачем, методом, аргументами, результатом і часом, приховування пароля та користувач `anonymous` при реєстрації, `EXECUTE_COMMAND`, `RENAME_DEVICE`, а читальний запит нового запису не створює (PR #167)
    - Підготувала звіт `reports/Report_Lab10.md`: архітектура аудиту, таблиця аудитованих операцій, SQL-запити до `audit_log`, результати тестів зі знімками, ризики
- Забіяка Денис:
    - Написав інтеграційні тести невдалих операцій `AuditFailureTest`: дубль команди (409), невалідні аргументи виконання (400, виконань у БД немає, а запис аудиту є), доступ гостя (403), повторна реєстрація пошти з прихованим паролем і повторне надання доступу (PR #172)
- Мошенський Олег:
    - Розмітив анотацією `@AuditAction` 14 методів сервісів, що змінюють дані (користувачі, пристрої, команди, виконання, доступи), для `register` приховав аргументи через `logParameters = false` (PR #168)

# Звіт за 11 групове завдання
Докладний звіт із конфігурацією безпеки, сценарієм блокування та зміни рівня логування: `reports/Report_Lab11.md`.
- Малій Олександра:
    - Підключила `spring-boot-starter-actuator`, відкрила через веб лише `health` і `loggers`, детальний звіт `health` показується тільки ролі `ADMIN`; задала облікові дані адміна через `ACTUATOR_ADMIN_USER` та `ACTUATOR_ADMIN_PASSWORD` (у prod без значення за замовчуванням), оновила `docker-compose.yml`, `.env.example` і `README.md` (PR #158)
    - Реалізувала `ActuatorSecurityConfiguration`: окремий `SecurityFilterChain` для службових адрес (`@Order(0)`), `health` відкритий усім, решта лише для `ADMIN` через HTTP Basic без сесії; адмін зберігається в пам'яті й має власний `AuthenticationManager` (`ProviderManager`), тому користувачі з бази (`owner@example.com`) отримують 401, а не 403; додала пароль адміна в `ProdProfileSecurityTest` (PR #159)
- Олійник Діана:
    - Підготувала звіт `reports/Report_Lab11.md`: архітектура захисту (таблиця ланцюгів безпеки), перелік перевірок блокування за результатами `ActuatorSecurityTest`, сценарій зміни рівня логування за `LogLevelChangeTest` з прикладом запиту для `curl.exe`, ризики
- Забіяка Денис:
    - Написав інтеграційні тести безпеки Actuator `ActuatorSecurityTest`: `health` без деталей для анонімів і з деталями для адміна, `loggers` дає 401 без пароля, з хибним паролем і для бізнес-користувача та 200 для адміна, невідкритий `env` не відповідає 200, REST-API без токена дає 401 (PR #171)
- Мошенський Олег:
    - Додав debug-повідомлення в `CommandExecutionServiceImpl.execute` і тест `LogLevelChangeTest`: зміна рівня логування `server.executions` через `/actuator/loggers` без перезапуску та 401 для анонімного запиту (PR #169)

# Звіт за 12 групове завдання
Докладний звіт із таблицею шести задач і результатами перевірки на двох інстансах: `reports/Report_Lab12.md`.
- Малій Олександра:
    - Підключила ShedLock (`shedlock-spring`, `shedlock-provider-jdbc-template`), налаштувала пул планувальника (4 потоки, префікс `smarthome-scheduler-`, очікування завершення задач при зупинці), додала `schema.sql` з таблицею `shedlock` і `SchedulingConfiguration` (`@EnableScheduling`, `@EnableSchedulerLock`, `LockProvider` із часом із БД) (PR #165)
    - Реалізувала три фонові задачі лише з `@Scheduled`: `SystemDiagnosticsTask` (`fixedDelay`, пам'ять і потоки вузла), `EntityCountsTask` (`fixedRate`, кількість пристроїв, команд і виконань) і `DatabasePingTask` (`cron` із поясом `Europe/Kyiv`, перевірка з'єднання з БД); інтервали беруться з налаштувань `smarthome.scheduling.*`; перевірила запуском застосунку зі скороченими інтервалами (PR #166)
- Олійник Діана:
    - Підготувала запуск двох інстансів на спільній PostgreSQL: змінила `docker-compose.yml` (діапазон портів `127.0.0.1:8080-8081:8080` для `--scale server=2`), додала `docker-compose.demo.yml` зі скороченими інтервалами задач; написала звіт `reports/Report_Lab12.md` (таблиця шести задач, налаштування пулу, `shedlock`, сценарій перевірки двох інстансів із SQL-запитами, ризики)
- Забіяка Денис:
    - Написав інтеграційні тести фонових задач: `ScheduledTasksTest` (у планувальнику зареєстровано шість задач пакета `server.scheduling`, три задачі `@Scheduled` пишуть очікувані рядки) і `ShedLockTasksTest` (замок із двох «вузлів», очищення старих виконань, добова статистика без дублів, звіт про пристрої без власника) (PR #173)
- Мошенський Олег:
    - Реалізував три фонові задачі під `@SchedulerLock`: очищення старих виконань, добову статистику виконань у `execution_daily_stats` і звіт про пристрої без власника (PR #170)


# Звіт за 13 групове завдання
Докладний звіт із прикладами запитів і відповідей, результатами тестів і таблицею розподілу задач: `reports/Report_Lab13.md`.
- Малій Олександра:
    - Підключила Spring AI (BOM `spring-ai-bom:2.1.0`, стартер Ollama), налаштувала адресу й модель через `OLLAMA_URL` та `OLLAMA_MODEL`, підняла ліміти multipart до 10 МБ, додала Record `ImageAnalysisResult` і `AiConfiguration` зі спільним `ChatClient` та системним промптом (PR #185)
    - Додала сутність `AiAnalysis` (таблиця `ai_analyses`) і `AiAnalysisRepository` на Spring Data JPA; пагінація історії через `findAll(Pageable)` (PR #186)
    - Перевірила ендпоінти через `curl.exe` в терміналі VS Code із реальною vision-моделлю `gemma3:4b` (розпізнавання фото чайника) і без Ollama (fallback), `415` для `.txt` і підробленого типу, `400`, `401`, історія з пагінацією; підготувала звіт `reports/Report_Lab13.md` зі знімками терміналу й розподілом задач, провела рев'ю й злиття PR #187 і #189
- Олійник Діана:
    - Написала заглушку `StubChatModel` і `StubChatModelConfiguration` (`@Primary`-бін у `src/test`) та інтеграційний тест `AiAnalysisFlowTest` із шести сценаріїв: збереження аналізу, fallback при помилці моделі, невідомий тип пристрою, `415`/`400` для невалідних файлів, пагінація історії, `401` без токена; додала очищення `ai_analyses` у `reset-data.sql` (PR #189)
- Забіяка Денис:
    - Реалізував `AiAnalysisController`: `POST /api/ai/analyses` (порожній файл `400`, формат за `Content-Type` і сигнатурою байтів, інакше `415`) та `GET` з пагінацією через `PagedModel`; додав `AiAnalysisResponse`, `UnsupportedImageFormatException` з обробником у `GlobalExceptionHandler` і `spring.ai.retry.max-attempts=0`, щоб fallback без Ollama повертався одразу (PR #187)
- Мошенський Олег:
    - Реалізував `ImageAnalysisService` і `ImageAnalysisServiceImpl`: зображення передається в `ChatClient` через `.media(...)`, відповідь мапиться в `ImageAnalysisResult` через `.entity(...)`; при помилці моделі зберігається резервне значення з `fallback = true`, невідомий `deviceType` замінюється на `UNKNOWN`, вимірюється час обробки (PR #188)
