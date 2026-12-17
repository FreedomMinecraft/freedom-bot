package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.UUID;

import ru.freedomminecraft.bot.guide.command.GuideDataSource.Clan;
import ru.freedomminecraft.bot.ui.callback.CallbackContext;
import ru.freedomminecraft.bot.ui.callback.CallbackHandler;
import ru.freedomminecraft.bot.ui.callback.CallbackResult;
import ru.freedomminecraft.bot.ui.dialog.Dialog;
import ru.freedomminecraft.bot.ui.dialog.DialogSessions;
import ru.freedomminecraft.bot.ui.format.Emoji;
import ru.freedomminecraft.bot.ui.format.Html;
import ru.freedomminecraft.bot.ui.reply.InlineButton;
import ru.freedomminecraft.bot.ui.reply.InlineKeyboard;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.guide.GuideRepository;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.ui.reply.Reply;

public final class ClanDescriptionCommand implements Command, CallbackHandler {
    private static final String PREFIX = "clandesc";
    private static final String OUTDATED = "Кнопка устарела. Откройте карточку клана заново.";
    private static final int LIMIT = 1000;

    private final DialogSessions dialogs;
    private final ClanCommand cards;
    private final LinkRepository links;
    private final GuideRepository repository;

    public ClanDescriptionCommand(LinkRepository links, GuideRepository repository,
                                  DialogSessions dialogs, ClanCommand cards) {
        this.dialogs = dialogs;
        this.cards = cards;
        this.links = links;
        this.repository = repository;
    }

    @Override
    public String name() {
        return "clandesc";
    }

    @Override
    public String description() {
        return "Изменить описание своего клана";
    }

    @Override
    public CommandGroup group() {
        return CommandGroup.GUIDE;
    }

    @Override
    public MenuSection section() {
        return MenuSection.GUIDE;
    }

    @Override
    public Reply execute(CommandContext context) {
        String text = context.argument() == null ? "" : context.argument().strip();
        if (dialogs.current(context.userId()).orElse(null) instanceof Editing) {
            return Reply.of(Html.line(Emoji.PENCIL, "Отправьте описание обычным сообщением или нажмите /cancel."));
        }
        synchronized (repository) {
            var link = links.findByUser(context.userId());
            if (link.isEmpty()) {
                return Reply.of(Html.line(Emoji.PENCIL, "Сначала привяжите игровой аккаунт через /link."));
            }
            var snapshot = repository.findClans();
            if (snapshot.isEmpty()) {
                return Reply.of(Html.line(Emoji.PENCIL, "Данные о кланах ещё не загружены."));
            }
            UUID player = link.get().playerId();
            var matches = snapshot.get().clans().stream()
                .filter(c -> player.equals(UUID.fromString(c.leaderUuid())))
                .limit(2).toList();
            if (matches.isEmpty()) {
                return Reply.of(Html.line(Emoji.PENCIL, "Менять описание может только глава клана."));
            }
            if (matches.size() > 1) {
                return Reply.of(Html.line(Emoji.PENCIL, "Откройте нужную карточку через /clans и нажмите «Изменить описание клана»."));
            }
            if (text.isBlank() || text.length() > LIMIT) {
                return Reply.of(Html.line(Emoji.PENCIL, "Отправьте /clandesc и новое описание через пробел (до 1000 символов)."));
            }
            repository.saveDescription(UUID.fromString(matches.getFirst().clanUuid()), text);
            return Reply.of(Html.line(Emoji.CHECK, "Описание сохранено. Откройте карточку через /clans."));
        }
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    static InlineButton editButton(UUID clanId, int page) {
        return new InlineButton(Emoji.PENCIL, "Изменить описание клана",
            PREFIX + SEPARATOR + page + "." + clanId);
    }

    @Override
    public CallbackResult handle(CallbackContext context) {
        long userId = context.userId();
        if (context.chatId() != userId) {
            return CallbackResult.notice("Откройте /clans в личном чате с ботом.");
        }
        String[] parts = context.payload().split("\\.", 2);
        if (parts.length != 2) {
            return CallbackResult.notice(OUTDATED);
        }
        synchronized (dialogs) {
            Dialog active = dialogs.current(userId).orElse(null);
            if (parts[0].equals("cancel")) {
                if (!(active instanceof Editing edit) || !edit.token.toString().equals(parts[1])) {
                    return CallbackResult.notice(OUTDATED);
                }
                dialogs.finish(userId);
                return CallbackResult.update(cards.byId(edit.clanId, edit.page, new CommandContext(userId, userId, "")));
            }
            if (active != null) {
                return CallbackResult.notice("Завершите текущее действие или отправьте /cancel.");
            }

            int page;
            UUID id;
            try {
                page = Integer.parseInt(parts[0]);
                id = UUID.fromString(parts[1]);
            } catch (IllegalArgumentException ex) {
                return CallbackResult.notice(OUTDATED);
            }
            if (page < 0 || !id.toString().equalsIgnoreCase(parts[1])) {
                return CallbackResult.notice(OUTDATED);
            }

            var clan = cards.ownedClan(id, userId);
            if (clan.isEmpty()) {
                return CallbackResult.notice("Изменить описание может только действующий глава этого клана.");
            }
            Editing edit = new Editing(clan.get(), page);
            Reply prompt = edit.prompt(clan.get());
            dialogs.moveTo(userId, edit);
            return CallbackResult.update(prompt);
        }
    }

    private final class Editing implements Dialog {
        private final UUID token = UUID.randomUUID();
        private final UUID clanId;
        private final UUID leaderId;
        private final int page;

        Editing(Clan clan, int page) {
            this.clanId = clan.id();
            this.leaderId = clan.leaderId();
            this.page = page;
        }

        private Reply withCancel(String text) {
            InlineButton cancel = new InlineButton(Emoji.CROSS, "Отмена", callbackData("cancel." + token));
            return Reply.withKeyboard(text, new InlineKeyboard(List.of(List.of(cancel))));
        }

        Reply prompt(Clan clan) {
            String description = clan.description().isBlank()
                ? Html.italic("Описания пока нет.") : Html.quote(GuidePages.shorten(clan.description(), LIMIT));
            return withCancel(Html.title(Emoji.PENCIL, "ОПИСАНИЕ КЛАНА") + "\n\n"
                + Html.field(Emoji.FLAG, "Клан", GuidePages.shorten(clan.name(), 120)) + "\n\n"
                + Html.subtitle(Emoji.BOOK, "ТЕКУЩЕЕ ОПИСАНИЕ") + "\n" + description + "\n\n"
                + "Отправьте новое описание одним сообщением до " + Html.bold(LIMIT + " символов") + ".\n"
                + Html.italic("После отправки описание сразу появится в карточке клана."));
        }

        @Override
        public Reply onText(CommandContext context) {
            long userId = context.userId();
            if (context.chatId() != userId) {
                return Reply.of(Html.line(Emoji.LOCK, "Продолжите редактирование в личном чате с ботом."));
            }
            synchronized (dialogs) {
                if (dialogs.current(userId).orElse(null) != this) {
                    return Reply.of(Html.line(Emoji.WARNING, "Редактирование уже завершено."));
                }
                String text = context.argument().strip();
                if (text.isEmpty() || text.length() > LIMIT) {
                    return withCancel(Html.line(Emoji.WARNING,
                        "Введите от 1 до " + LIMIT + " символов. Попробуйте ещё раз."));
                }

                synchronized (repository) {
                    synchronized (links) {
                        if (cards.ownedClan(clanId, userId).filter(c -> leaderId.equals(c.leaderId())).isEmpty()) {
                            dialogs.finish(userId);
                            return Reply.of(Html.line(Emoji.FORBIDDEN,
                                "Описание не сохранено. Вы больше не можете редактировать этот клан. Откройте /clans."));
                        }
                        repository.saveDescription(clanId, text);
                    }
                }
                dialogs.finish(userId);
                Reply card = cards.byId(clanId, page, context);
                return new Reply(Html.line(Emoji.CHECK, "Описание сохранено.") + "\n\n" + card.text(), card.keyboard());
            }
        }
    }
}
