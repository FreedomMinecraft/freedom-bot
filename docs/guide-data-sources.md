# Источники данных о расах и кланах

Решение по [задаче 8.1 (#49)](https://github.com/FreedomMinecraft/freedom-bot/issues/49). Данные собирает Freedom Plugin на игровом сервере. В задаче 8.2 плагин будет отправлять их боту по существующему HTTPS API, а бот будет сохранять их в SQLite. [Хранение данных](storage.md)

## Кланы — UltimateClans

Используем официальный Java API UltimateClans. В V9 список кланов доступен через `getClanAPI().getAllClansData()`. Из `ClanData` берём UUID клана, тег без цветового форматирования, UUID главы и данные для подсчёта участников. Для карточки также нужны игровые ники главы и заместителей. На установленной версии сверяем, что `getMods()` соответствует роли заместителя на Freedom и что глава учитывается в общем числе участников один раз. Версию API подбираем под установленную версию плагина. У V8 отдельный API. [API V9](https://github.com/UlrichBR/UClans-API) · [Список кланов](https://github.com/UlrichBR/UClans-API/blob/main/src/main/java/me/ulrich/clans/api/ClanAPIManager.java) · [Поля клана](https://github.com/UlrichBR/UClans-API/blob/main/src/main/java/me/ulrich/clans/data/ClanData.java) · [API V8](https://github.com/UlrichBR/UClansV8-API)

Описание для путеводителя хранится в SQLite бота по UUID клана. Его может изменить глава с привязанным аккаунтом. Синхронизация обновляет серверные поля и сохраняет описание, заданное через бота. Для контракта 8.2 это уточняет формулировку #50, где описание указано среди полей от плагина. [Правила карточки клана](../README.md#кланы) · [Задача 8.2 (#50)](https://github.com/FreedomMinecraft/freedom-bot/issues/50) · [Задача 8.4 (#52)](https://github.com/FreedomMinecraft/freedom-bot/issues/52)

## Расы — Origins-Reborn

Каталог загруженных рас основного слоя получаем через `AddonLoader.getOrigins("origin")`. Для путеводителя считаем игроков по текущим сохранённым назначениям, включая офлайн-игроков. Каждую публичную расу показываем и при нуле игроков. Набор публичных рас сверяем с актуальным списком Freedom. Боту передаём названия и итоговые счётчики. [Загрузчик рас](https://github.com/cometcake575/Origins-Reborn-Source/blob/main/core/src/main/java/com/starshootercity/AddonLoader.java) · [Вики Freedom](https://freedom-minecraft.gitbook.io/wiki/start-game/races)

Сохранённые назначения читаем из конфигурации в памяти через `OriginSwapper.getOriginFileConfiguration()`. В сборке 2.10.11 текущая раса хранится в поле `origin` под UUID игрока. В старом формате значение может лежать строкой прямо под UUID. Оба формата читаем без изменений конфигурации, поскольку вызов `getStoredOrigin(UUID, layer)` может мигрировать старую запись и сохранить файл. Наличие методов и поведение миграции проверены в опубликованном JAR 2.10.11 для Minecraft 26.3. [Релиз](https://modrinth.com/plugin/origins-reborn/version/XneO23OF) · [Чтение и сохранение назначений](https://github.com/cometcake575/Origins-Reborn-Source/blob/main/core/src/main/java/com/starshootercity/OriginSwapper.java)

## Проверка на Freedom

Перед реализацией 8.2 сверяем версии обоих плагинов на Leaf. На одном примере подтверждаем, что раса офлайн-игрока входит в счётчик. На одном клане сверяем главу, заместителей и общее число участников с карточкой в игре.
