package ru.freedomminecraft.bot.guide.command;

import java.util.Optional;
import java.util.UUID;

import ru.freedomminecraft.bot.ui.command.Command;
import ru.freedomminecraft.bot.ui.command.CommandContext;
import ru.freedomminecraft.bot.ui.command.CommandGroup;
import ru.freedomminecraft.bot.ui.command.MenuSection;
import ru.freedomminecraft.bot.guide.GuideRepository;
import ru.freedomminecraft.bot.link.account.LinkRepository;
import ru.freedomminecraft.bot.ui.reply.Reply;

public final class ClanDescriptionCommand implements Command {
    private final LinkRepository links;
    private final GuideRepository repository;

    public ClanDescriptionCommand(LinkRepository links, GuideRepository repository) {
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
    public Optional<String> button() {
        return Optional.of("Изменить описание клана");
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
        synchronized (repository) {
            var link = links.findByUser(context.userId());
            if (link.isEmpty()) {
                return Reply.of("Сначала привяжите игровой аккаунт через /link.");
            }
            var snapshot = repository.findClans();
            if (snapshot.isEmpty()) {
                return Reply.of("Данные о кланах ещё не загружены.");
            }
            UUID player = link.get().playerId();
            var matches = snapshot.get().clans().stream()
                .filter(c -> player.equals(UUID.fromString(c.leaderUuid())))
                .limit(2).toList();
            if (matches.isEmpty()) {
                return Reply.of("Менять описание может только глава клана.");
            }
            if (matches.size() > 1) {
                return Reply.of("У аккаунта несколько кланов. Обратитесь к администратору.");
            }
            if (text.isBlank() || text.length() > 1000) {
                return Reply.of("Отправьте /clandesc и новое описание через пробел (до 1000 символов).");
            }
            repository.saveDescription(UUID.fromString(matches.getFirst().clanUuid()), text);
            return Reply.of("Описание сохранено. Откройте карточку через /clans.");
        }
    }
}
