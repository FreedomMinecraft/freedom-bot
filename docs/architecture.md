# Архитектура Freedom Bot

Freedom Bot представляет собой многомодульный Maven-проект,
состоящий из трёх модулей:

- `bot` — Telegram-бот, обработка команд и хранение данных.
- `plugin` — Minecraft-плагин, взаимодействующий с ботом через HTTP API.
- `common` — общие классы запросов и ответов API.

## Диаграмма классов

На диаграмме представлены основные классы Telegram-бота
и их взаимодействие на примере управления подписками.

```mermaid
classDiagram
    direction TB

    class TelegramBot {
        +consume(Update update)
    }

    class CommandDispatcher {
        +dispatch(long chatId, long userId, String text)
    }

    class CommandParser {
        +parse(String text)
        +normalizeName(String rawName)
    }

    class CommandRegistry {
        +register(Command command)
        +find(String name)
        +all()
    }

    class Command {
        <<interface>>
        +name() String
        +description() String
        +execute(CommandContext context) Reply
        +group() CommandGroup
        +button()
        +section() MenuSection
    }

    class SubscribeCommand {
        +name() String
        +description() String
        +execute(CommandContext context) Reply
    }

    class CallbackDispatcher {
        +register(CallbackHandler handler)
        +dispatch(long chatId, long userId, int messageId, String data)
    }

    class CallbackHandler {
        <<interface>>
        +prefix() String
        +handle(CallbackContext context) CallbackResult
    }

    class SubscriptionMenu {
        +menuFor(long userId) Reply
        +handle(CallbackContext context) CallbackResult
    }

    class SubscriptionRepository {
        <<interface>>
        +subscribe(long userId, NewsCategory category) void
        +unsubscribe(long userId, NewsCategory category) void
        +categoriesOf(long userId)
        +subscribersOf(NewsCategory category)
    }

    class InMemorySubscriptionRepository

    class JdbcSubscriptionRepository {
        -Connection connection
    }

    TelegramBot --> CommandDispatcher
    TelegramBot --> CallbackDispatcher

    CommandDispatcher --> CommandParser
    CommandDispatcher --> CommandRegistry
    CommandDispatcher ..> Command : execute

    CommandRegistry "1" --> "0..*" Command : хранит
    Command <|.. SubscribeCommand

    CallbackDispatcher "1" --> "0..*" CallbackHandler : хранит
    CallbackHandler <|.. SubscriptionMenu

    SubscribeCommand --> SubscriptionMenu
    SubscriptionMenu --> SubscriptionRepository

    SubscriptionRepository <|.. InMemorySubscriptionRepository
    SubscriptionRepository <|.. JdbcSubscriptionRepository
```

Для читаемости показаны основные зависимости и методы.
Вспомогательные классы, конструкторы и остальные команды опущены.

## Назначение классов

| Класс | Назначение |
|---|---|
| `TelegramBot` | Адаптер Telegram API, принимающий обновления и отправляющий ответы |
| `CommandDispatcher` | Обработка входящих команд |
| `CommandParser` | Разбор текста команды и её аргументов |
| `CommandRegistry` | Регистрация и поиск команд |
| `Command` | Общий интерфейс команд |
| `SubscribeCommand` | Обработка команды `/subscribe` |
| `CallbackDispatcher` | Обработка нажатий inline-кнопок |
| `CallbackHandler` | Общий интерфейс обработчиков нажатий |
| `SubscriptionMenu` | Формирование меню и управление подписками |
| `SubscriptionRepository` | Интерфейс хранилища подписок |
| `InMemorySubscriptionRepository` | Хранение подписок в оперативной памяти |
| `JdbcSubscriptionRepository` | Хранение подписок в SQLite через JDBC |

## Пример обработки команды

1. Пользователь отправляет команду `/subscribe`.
2. `TelegramBot` получает обновление от Telegram.
3. `CommandDispatcher` передаёт текст в `CommandParser`.
4. `CommandRegistry` находит зарегистрированную команду.
5. Диспетчер вызывает метод `execute()` у `SubscribeCommand`.
6. `SubscriptionMenu` получает текущие подписки через `SubscriptionRepository`.
7. Пользователь получает меню с inline-кнопками.
8. При нажатии кнопки `CallbackDispatcher` вызывает обработчик `SubscriptionMenu`.
9. Обработчик изменяет подписки пользователя и обновляет меню.

## Применение принципов ООП

### Инкапсуляция

Внутреннее состояние объектов скрыто с помощью модификатора `private`.
Работа с данными осуществляется через публичные методы.

Например, `CommandRegistry` самостоятельно управляет коллекцией команд,
предоставляя методы `register()`, `find()` и `all()`.

### Абстракция

Интерфейсы `Command`, `CallbackHandler` и `SubscriptionRepository`
определяют общие контракты взаимодействия с объектами.

Остальным компонентам достаточно знать методы интерфейса
без подробностей их реализации.

### Наследование

Класс `TelegramBot` наследуется от `DefaultLongPollingUpdateConsumer`
библиотеки TelegramBots и переопределяет метод `consume()`.

### Полиморфизм

Диспетчер работает с различными командами через интерфейс `Command`,
вызывая общий метод `execute()`.

Конкретное поведение определяется реализацией команды.

Аналогично, `SubscriptionMenu` может работать с разными реализациями
`SubscriptionRepository`.

## Применение принципов SOLID

- **SRP (Single Responsibility Principle)** — разбор команд,
  их регистрация и выполнение разделены между `CommandParser`,
  `CommandRegistry` и `CommandDispatcher`.
- **OCP (Open/Closed Principle)** — новая команда добавляется
  через реализацию интерфейса `Command` и регистрацию в реестре
  без изменения логики диспетчера.
- **LSP (Liskov Substitution Principle)** — реализации
  `SubscriptionRepository` могут использоваться через общий контракт
  с сохранением ожидаемого поведения операций над подписками.
- **ISP (Interface Segregation Principle)** — обработка команд
  и нажатий кнопок разделена между интерфейсами `Command`
  и `CallbackHandler`.
- **DIP (Dependency Inversion Principle)** — `SubscriptionMenu`
  зависит от интерфейса `SubscriptionRepository`.
  Конкретная реализация передаётся через конструктор.

## Используемые паттерны проектирования

| Паттерн | Применение |
|---|---|
| Command | Представление команд отдельными объектами |
| Repository | Отделение логики работы с данными от способа их хранения |
| Adapter | Взаимодействие Telegram API с внутренней логикой бота через `TelegramBot` |

Зависимости компонентов передаются через конструкторы,
а их создание и связывание выполняются в `Main`.
