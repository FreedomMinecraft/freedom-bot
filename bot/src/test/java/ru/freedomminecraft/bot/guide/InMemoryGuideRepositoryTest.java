package ru.freedomminecraft.bot.guide;

public class InMemoryGuideRepositoryTest extends GuideRepositoryContractTest{
    @Override
    protected GuideRepository createRepository(){
        return new InMemoryGuideRepository();
    }
}
