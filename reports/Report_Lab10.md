# Звіт за груповим завданням 10

## Архітектура аудиту

Аудит працює на рівні сервісів. Контролер викликає Spring-проксі сервісу; проксі запускає `AuditLoggingAspect` навколо методу з `@AuditAction`. Порада виконує сервісну операцію, у `finally` створює `AuditLogEntity` та передає його окремому компоненту `AuditLogWriter`. Writer зберігає рядок у `audit_log` через Spring Data JPA.

```text
REST-контролер
    → Spring AOP proxy
        → AuditLoggingAspect (@Around, @Order(1))
            → сервісний метод (@AuditAction)
            → AuditLogWriter (окрема транзакція REQUIRES_NEW)
                → AuditLogRepository → audit_log
```

Порада запам'ятовує результат або виняток і в будь-якому разі намагається записати аудит. Після запису виняток бізнес-операції передається далі, тому HTTP-обробка зберігає свої звичні статуси `4xx`/`5xx`. `@Order(1)` розміщує пораду аудиту зовнішньою відносно сервісних перехоплювачів, зокрема перевірки `@PreAuthorize`; завдяки цьому відмови доступу також потрапляють до журналу.

Запис виконується в окремому біна `AuditLogWriter` з `Propagation.REQUIRES_NEW`. Це створює окрему транзакцію, яка не відкочується разом із бізнес-транзакцією. Окремий бін потрібен, щоб виклик проходив через Spring-проксі й не став self-invocation.

Анотація `@AuditAction` розташована в `common` (`com.springbt.smarthome.common.audit`). Модуль `server.audit` залежить від `executions` через слухач події виконання команд; якщо б модулі `devices`, `commands` чи `executions` імпортували анотацію з `server.audit`, це створило б цикл залежностей Modulith.

У `AuditLoggingAspect` використано `@Around("@annotation(auditAction)")`. Анотації розміщені на методах реалізацій (`…Impl`), щоб pointcut знаходив анотацію саме на цільовому методі. Для `UserServiceImpl.register` встановлено `logParameters = false`: аргументи замінюються на `[hidden]`, щоб пароль не записувався до `audit_log`.

## Аудитовані операції

| `action` | Сервісний метод |
|---|---|
| `REGISTER_USER` | `UserServiceImpl.register` |
| `RENAME_USER` | `UserServiceImpl.rename` |
| `DELETE_USER` | `UserServiceImpl.delete` |
| `CREATE_DEVICE` | `DeviceServiceImpl.create` |
| `RENAME_DEVICE` | `DeviceServiceImpl.rename` |
| `DELETE_DEVICE` | `DeviceServiceImpl.delete` |
| `GRANT_ACCESS` | `DeviceAccessService.grant` |
| `REVOKE_ACCESS` | `DeviceAccessService.revoke` |
| `CREATE_COMMAND` | `CommandServiceImpl.create` |
| `UPDATE_COMMAND` | `CommandServiceImpl.update` |
| `DELETE_COMMAND` | `CommandServiceImpl.delete` |
| `EXECUTE_COMMAND` | `CommandExecutionServiceImpl.execute` |
| `DELETE_EXECUTION` | `CommandExecutionServiceImpl.delete` |

Запити читання не мають `@AuditAction`. Також не аудитуються помилки валідації `@Valid`, що виникають у контролері до виклику сервісу, та `AuthService.login`, оскільки результат входу містить JWT.

## Запити до `audit_log`

```sql
-- Останні операції
select action, username, success, error_type, performed_at
from audit_log
order by performed_at desc;

-- Кількість записів за дією
select action, count(*) as row_count
from audit_log
group by action
order by action;

-- Невдалі операції та причина
select action, username, error_type, error_message, performed_at
from audit_log
where success = false
order by performed_at desc;

-- Переконатися, що пароль не потрапив до журналу
select count(*) as password_matches
from audit_log
where arguments like '%Secr3tPassw0rd%'
   or result like '%Secr3tPassw0rd%'
   or error_message like '%Secr3tPassw0rd%';
```

У PostgreSQL `success` у текстовому виводі відображається як `t`/`f` (`true`/`false`). Назви полів Java `methodName`, `errorType`, `errorMessage`, `performedAt` і `durationMs` у таблиці мають snake_case: `method_name`, `error_type`, `error_message`, `performed_at`, `duration_ms`.

## Приклади записів

Нижче — знеособлений вивід запиту, отриманий у PostgreSQL Testcontainers під час інтеграційного сценарію. UUID, email і часові мітки залежать від конкретного запуску. `NULL` означає відсутнє значення в колонці.

```text
action         | username        | success | error_type                                                     | arguments
REGISTER_USER  | anonymous       | t       | NULL                                                           | [hidden]
CREATE_DEVICE  | owner@example.com | t     | NULL                                                           | [Audit Lamp, LAMP, <connection-token>]
CREATE_COMMAND | owner@example.com | f       | server.commands.CommandAlreadyExistsException                 | [..., turn_on, ...]
CREATE_COMMAND | guest@example.com| f       | org.springframework.security.authorization.AuthorizationDeniedException | [..., guest_command, ...]
```

Успішна реєстрація відповіла `201`; її рядок має `username = anonymous`, `arguments = [hidden]`, а пароль відсутній у `arguments`, `result` та `error_message` (`password_matches = 0`). Створення пристрою завершилося успішно (`success = t`). Повторне створення команди повернуло `409 Conflict`, але аспект зберіг рядок із `success = f` та `CommandAlreadyExistsException`. Спроба гостя створити команду повернула `403 Forbidden` і була записана з `AuthorizationDeniedException`.

![Приклади рядків audit_log з виводу тестового SQL-запиту](screenshots/lab10/audit_log_samples.png)

## Результати тестування

- `.\gradlew.bat :server:test --tests "server.integration.Audit*"` — `AuditFailureTest`: 5 тестів пройшли, помилок немає
- `.\gradlew.bat clean check` на поточній `main` — `BUILD SUCCESSFUL`, 304 тести пройшли, помилок і пропусків немає (23 задачі виконано). Знімок підсумку:

![Результат clean check](screenshots/lab10/clean_check.png)

Для відтворюваного запуску обох аудитних тест-класів зведіть #148 до `main` і повторіть команду `.\gradlew.bat :server:test --tests "server.integration.Audit*"` та `.\gradlew.bat clean check`.

## Ризики, що лишилися

- Помилки `@Valid`, виявлені в контролері до входу в сервіс, не потрапляють до аудиту.
- `AuthService.login` не аудитується, оскільки `IssuedToken` містить JWT.
- Для `audit_log` не налаштовано очищення чи політику зберігання; таблиця зростатиме.
- Аргументи сервісів можуть містити персональні або інші чутливі дані. `logParameters = false` застосовано до реєстрації, але інші методи потребують окремої оцінки; у створенні пристрою аргументи містять pairing token.
- Використовується `spring.jpa.hibernate.ddl-auto=update` замість версіонованих міграцій схеми.

