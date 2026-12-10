package ru.freedomminecraft.bot.twofactor;

public class InMemoryTrustedIpRepositoryTest extends TrustedIpRepositoryContractTest {
    @Override
    protected TrustedIpRepository createRepository() {
        return new InMemoryTrustedIpRepository();
    }
}
