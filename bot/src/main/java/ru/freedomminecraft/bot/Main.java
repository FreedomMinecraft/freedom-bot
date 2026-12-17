package ru.freedomminecraft.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.io.IOException;
import java.time.Clock;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import ru.freedomminecraft.bot.guide.command.*;
import ru.freedomminecraft.bot.guide.GuideRepository;
import ru.freedomminecraft.bot.guide.GuideSync;
import ru.freedomminecraft.bot.guide.InMemoryGuideRepository;
import ru.freedomminecraft.bot.guide.JdbcGuideRepository;
import ru.freedomminecraft.bot.news.command.SubscribeCommand;
import ru.freedomminecraft.bot.config.BotConfig;
import ru.freedomminecraft.bot.config.DatabaseConfig;
import ru.freedomminecraft.bot.ui.command.CommandDispatcher;
import ru.freedomminecraft.bot.ui.command.CommandHint;
import ru.freedomminecraft.bot.ui.command.CommandParser;
import ru.freedomminecraft.bot.ui.command.CommandRegistry;
import ru.freedomminecraft.bot.ui.command.basic.*;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.menu.MainMenu;
import ru.freedomminecraft.bot.guide.serverinfo.ServerInfo;
import ru.freedomminecraft.bot.guide.serverinfo.source.ServerInfoSource;
import ru.freedomminecraft.bot.guide.serverinfo.source.ServerInfoSources;
import ru.freedomminecraft.bot.news.subscription.InMemorySubscriptionRepository;
import ru.freedomminecraft.bot.news.subscription.JdbcSubscriptionRepository;
import ru.freedomminecraft.bot.news.subscription.SubscriptionRepository;
import ru.freedomminecraft.bot.news.command.SubscriptionMenu;
import ru.freedomminecraft.bot.telegram.TelegramBot;
import ru.freedomminecraft.bot.telegram.TelegramPostSender;
import ru.freedomminecraft.bot.news.LoggingNewsListener;
import ru.freedomminecraft.bot.news.NewsChannel;
import ru.freedomminecraft.bot.ui.callback.CallbackDispatcher;
import ru.freedomminecraft.bot.news.broadcast.NewsBroadcaster;
import ru.freedomminecraft.bot.news.broadcast.Throttle;
import ru.freedomminecraft.bot.api.ApiConfig;
import ru.freedomminecraft.bot.api.ApiKeyCheck;
import ru.freedomminecraft.bot.api.ApiServer;
import ru.freedomminecraft.bot.api.RateLimiter;
import ru.freedomminecraft.bot.link.code.InMemoryLinkCodeRepository;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.link.code.JdbcLinkCodeRepository;
import ru.freedomminecraft.bot.link.account.JdbcLinkRepository;
import ru.freedomminecraft.bot.link.code.LinkCodeGenerator;
import ru.freedomminecraft.bot.link.code.LinkCodeRepository;
import ru.freedomminecraft.bot.link.code.LinkCodes;
import ru.freedomminecraft.bot.link.command.LinkCommand;
import ru.freedomminecraft.bot.link.command.MeCommand;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.link.command.AccountLinking;
import ru.freedomminecraft.bot.link.AttemptLimiter;
import ru.freedomminecraft.bot.telegram.TelegramMessageSender;
import ru.freedomminecraft.bot.telegram.TelegramCommandHints;
import ru.freedomminecraft.bot.privacy.command.ConsentCommand;
import ru.freedomminecraft.bot.privacy.ConsentRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.privacy.JdbcConsentRepository;
import ru.freedomminecraft.bot.privacy.command.DeleteDataCommand;
import ru.freedomminecraft.bot.privacy.command.MyDataCommand;
import ru.freedomminecraft.bot.privacy.PersonalData;
import ru.freedomminecraft.bot.login.TrustedIpRepository;
import ru.freedomminecraft.bot.login.InMemoryTrustedIpRepository;
import ru.freedomminecraft.bot.login.JdbcTrustedIpRepository;
import ru.freedomminecraft.bot.login.LoginAttemptRepository;
import ru.freedomminecraft.bot.login.InMemoryLoginAttemptRepository;
import ru.freedomminecraft.bot.login.JdbcLoginAttemptRepository;
import ru.freedomminecraft.bot.login.LoginConfirmation;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);
    private static final int API_REQUESTS_PER_MINUTE = 600;

    public static void main(String[] args) throws TelegramApiException, SQLException {
        BotConfig config = BotConfig.fromEnvironment(System.getenv());

        Optional<Connection> database = openDatabase(config);
        SubscriptionRepository subscriptions = openSubscriptions(database);
        LinkRepository links = openLinks(database);
        ConsentRepository consents = openConsents(database);
        TrustedIpRepository trustedIps = openTrustedIps(database);
        LoginAttemptRepository attempts = openLoginAttempts(database);
        Clock clock = Clock.systemUTC();
        LinkCodes codes = new LinkCodes(openLinkCodes(database), new LinkCodeGenerator(), clock);

        ServerInfoSource source = ServerInfoSources.fromEnvironment(System.getenv());
        log.info("Данные о сервере: {}", source);
        ServerInfo info = source.load();
        SubscriptionMenu subscriptionMenu = new SubscriptionMenu(subscriptions);
        DialogSessions dialogs = new DialogSessions();
        CancelCommand cancel = new CancelCommand(dialogs);
        ConsentCommand consent = new ConsentCommand(consents, clock);
        TelegramClient client = new OkHttpTelegramClient(config.token());
        TelegramMessageSender sender = new TelegramMessageSender(client);
        LoginConfirmation login = new LoginConfirmation(links, consents,
            trustedIps, attempts, sender::sendOrThrow, clock);

        PersonalData personalData = new PersonalData(consents, subscriptions,
            links, codes, dialogs, trustedIps, login);
        DeleteDataCommand deleteData = new DeleteDataCommand(personalData);
        MeCommand me = new MeCommand(links, login);

        CommandRegistry registry = new CommandRegistry();
        MainMenu mainMenu = new MainMenu(registry);
        registry.register(new StartCommand(mainMenu));
        registry.register(new MenuCommand(mainMenu));
        registry.register(new HelpCommand(registry));
        registry.register(new AboutCommand());
        registry.register(new SubscribeCommand(subscriptionMenu));
        registry.register(cancel);
        registry.register(consent);
        LinkCommand link = new LinkCommand(links, codes, dialogs, consents);
        registry.register(link);
        registry.register(me);
        registry.register(new MyDataCommand(personalData));
        registry.register(deleteData);
        registry.register(new AdminsCommand(info.admins(), info.support()));
        registry.register(new EventorsCommand(info.eventors()));
        registry.register(new MediaCommand(info.media()));
        registry.register(new ChatsCommand(info.chats()));
        GuideRepository guideRepository = openGuide(database);
        GuideSync guide = new GuideSync(guideRepository);
        RacesCommand races = new RacesCommand(guide.races());
        ClansCommand clans = new ClansCommand(guide.clans());
        ClanCommand clan = new ClanCommand(guide.clans(), links);
        ClanDescriptionCommand clanDescription = new ClanDescriptionCommand(links, guideRepository, dialogs, clan);
        registry.register(races);
        registry.register(clans);
        registry.register(clan);
        registry.register(clanDescription);
        registry.register(new PingCommand());
        registry.register(new AuthorCommand());

        CommandDispatcher dispatcher = new CommandDispatcher(new CommandParser(), registry, dialogs);
        new TelegramCommandHints(client).publish(CommandHint.from(registry));
        AccountLinking linking = new AccountLinking(links, codes, dialogs,
            new TelegramMessageSender(client), clock, new AttemptLimiter(clock));

        CallbackDispatcher callbacks = new CallbackDispatcher();
        callbacks.register(subscriptionMenu);
        callbacks.register(mainMenu);
        callbacks.register(new GuideCallbacks(races, clans, clan));
        callbacks.register(clanDescription);
        callbacks.register(cancel);
        callbacks.register(linking);
        callbacks.register(link);
        callbacks.register(me);
        callbacks.register(consent);
        callbacks.register(deleteData);
        callbacks.register(login);
        Optional<NewsChannel> news = openNewsChannel(config, subscriptions, client);

        TelegramBotsLongPollingApplication application = new TelegramBotsLongPollingApplication();
        application.registerBot(config.token(), new TelegramBot(client, dispatcher, callbacks, news));

        startApi(config, linking, login, guide);
        log.info("Бот запущен.");
    }

    private static Optional<Connection> openDatabase(BotConfig config) throws SQLException{
        if (config.database().isEmpty()) {
            log.warn("DB_URL не задан: подписки и привязки хранятся в памяти и пропадут при перезапуске.");
            return Optional.empty();
        }
        DatabaseConfig database = config.database().get();
        Connection connection = DriverManager.getConnection(database.url(), database.user(), database.password());
        log.info("Данные хранятся в базе: {}", database.url());
        return Optional.of(connection);
    }

    private static SubscriptionRepository openSubscriptions(Optional<Connection> database) {
        if (database.isEmpty()) {
            return new InMemorySubscriptionRepository();
        }
        return new JdbcSubscriptionRepository(database.get());
    }

    private static LinkRepository openLinks(Optional<Connection> database) {
        if (database.isEmpty()) {
            return new InMemoryLinkRepository();
        }
        return new JdbcLinkRepository(database.get());
    }


    private static ConsentRepository openConsents(Optional<Connection> database) {
        if (database.isEmpty()) {
            return new InMemoryConsentRepository();
        }
        return new JdbcConsentRepository(database.get());
    }

    private static TrustedIpRepository openTrustedIps(Optional<Connection> database){
        if (database.isEmpty()){
            return new InMemoryTrustedIpRepository();
        }
        return new JdbcTrustedIpRepository(database.get());
    }

    private static GuideRepository openGuide(Optional<Connection> database){
        if (database.isEmpty()){
            return new InMemoryGuideRepository();
        }
        return new JdbcGuideRepository(database.get());
    }

    private static LoginAttemptRepository openLoginAttempts(Optional<Connection> database) {
        if (database.isEmpty()) {
            return new InMemoryLoginAttemptRepository();
        }
        return new JdbcLoginAttemptRepository(database.get());
    }

    private static LinkCodeRepository openLinkCodes(Optional<Connection> database) {
        if (database.isEmpty()) {
            return new InMemoryLinkCodeRepository();
        }
        return new JdbcLinkCodeRepository(database.get());
    }

    private static Optional<NewsChannel> openNewsChannel(BotConfig config, SubscriptionRepository subscriptions, TelegramClient client){
        if (config.newsChannelId().isEmpty()){
            log.warn("NEWS_CHANNEL_ID не задан: посты канала бот не читает.");
            return Optional.empty();
        }
        long channelId = config.newsChannelId().get();
        NewsChannel channel = new NewsChannel(channelId);
        channel.subscribe(new LoggingNewsListener());
        channel.subscribe(new NewsBroadcaster(
            subscriptions,
            new TelegramPostSender(client),
            Throttle.every(NewsBroadcaster.TELEGRAM_PAUSE),
            Executors.newSingleThreadExecutor()));
        log.info("Бот слушает канал новостей: {}", channelId);
        return Optional.of(channel);
    }

    private static void startApi(BotConfig config, AccountLinking linking,
                                 LoginConfirmation login, GuideSync guide) {
        if (config.api().isEmpty()) {
            log.warn("API_KEY не задан: HTTP API бота выключен.");
            return;
        }
        ApiConfig api = config.api().get();
        try {
            ApiServer server = new ApiServer(api.port(), new ApiKeyCheck(api.key()),
                RateLimiter.perMinute(API_REQUESTS_PER_MINUTE), linking, login, guide);
            server.start();
            Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
            log.info("HTTP API слушает порт {}.", api.port());
        } catch (IOException e) {
            log.error("Не удалось запустить HTTP API на порту {}", api.port(), e);
        }
    }
}
