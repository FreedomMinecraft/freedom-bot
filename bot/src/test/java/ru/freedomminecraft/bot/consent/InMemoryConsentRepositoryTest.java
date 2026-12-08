package ru.freedomminecraft.bot.consent;

public class InMemoryConsentRepositoryTest extends ConsentRepositoryContractTest {
    @Override
    protected ConsentRepository createRepository() {
        return new InMemoryConsentRepository();
    }
}
