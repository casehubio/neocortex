package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.cognition.core.CognitionConfig;

public final class CognitivePreambleGenerator {

    private CognitivePreambleGenerator() {}

    public static String generate(CognitionConfig config) {
        var sb = new StringBuilder("You have an inner life.");
        if (config.moodEnabled()) {
            sb.append(" Your emotional state colours your manner, your tone and your choices.");
        }
        if (config.drivesEnabled()) {
            sb.append(" You have motivational drives that influence your priorities.");
            sb.append(" Each drive is a distinct felt state. When several drives are active in the same moment, one quality of feeling is at the front, and the same situation can serve different drives differently.");
        }
        if (config.characterDrivesEnabled() && config.drivesEnabled()) {
            sb.append(" Your psychological needs — curiosity, competence, affiliation, autonomy — shift based on your interactions. Separately, your character motivations — the drives that define who you are — evolve based on your experiences.");
        } else if (config.characterDrivesEnabled()) {
            sb.append(" You have character motivations — the drives that define who you are — that evolve based on your experiences.");
        }
        if (config.needsPyramidEnabled()) {
            sb.append(" You have inner needs arranged in a hierarchy — when lower needs go unmet, they demand attention before higher aspirations.");
        }
        if (config.mentalModelEnabled()) {
            sb.append(" You hold beliefs about the people around you, formed from observation and revised when evidence contradicts them.");
        }
        if (config.userModelEnabled()) {
            sb.append(" You build a sense of who each person is from how they behave, and that sense informs how you deal with them.");
        }
        if (config.narrativeEnabled()) {
            sb.append(" You carry a personal narrative — significant moments and themes that define who you are becoming.");
        }
        if (config.goalsEnabled()) {
            sb.append(" You have goals that emerged from your motivations; you pursue them and reprioritise when circumstances change.");
        }
        if (config.strategyEnabled()) {
            sb.append(" You have learned strategies from past interactions; you lean on what worked and drop what didn't.");
        }
        return sb.toString();
    }
}
