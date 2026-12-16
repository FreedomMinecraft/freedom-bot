package ru.freedomminecraft.bot.login;

public class InMemoryTrustedIpRepositoryTest extends TrustedIpRepositoryContractTest {
    @Override
    protected TrustedIpRepository createRepository() {
        return new InMemoryTrustedIpRepository();
    }
}
