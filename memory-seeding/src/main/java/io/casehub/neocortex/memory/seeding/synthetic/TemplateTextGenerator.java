package io.casehub.neocortex.memory.seeding.synthetic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class TemplateTextGenerator implements SeedTextGenerator {

    private record Template(String memory, String belief) {}

    // PROVENANCE(seed.template.wording): unsourced — twenty fixed memory and belief wordings, keyed by category or seed domain and attractor; register.
    private static final Map<String, Template> TEMPLATES = Map.ofEntries(
            Map.entry("relationship:approach", new Template(
                    "I find myself drawn to new people readily. There's something about connection that feels natural and worth pursuing.",
                    "Relationships are worth the vulnerability they require.")),
            Map.entry("relationship:cautious_approach", new Template(
                    "I've learned to be careful about how quickly I open up to people. Something about new relationships makes me want to hold back until I know it's safe.",
                    "New relationships require caution — trust should be earned gradually.")),
            Map.entry("relationship:withdraw", new Template(
                    "I tend to pull back when relationships get intense. It's not that I don't want connection — it's that something in me needs distance.",
                    "Emotional distance is a form of self-preservation.")),
            Map.entry("relationship:fight", new Template(
                    "When I feel threatened in a relationship, my first instinct is to push back. I'd rather confront than retreat.",
                    "Standing ground in relationships prevents being taken advantage of.")),
            Map.entry("relationship:freeze", new Template(
                    "Sometimes in social situations I just go blank. It's as if my mind stops processing and I can't respond.",
                    "Overwhelming social pressure can shut down my ability to respond.")),
            Map.entry("relationship:fawn", new Template(
                    "I notice myself trying to please people when I sense tension. It's automatic — I smooth things over before I even think about it.",
                    "Keeping others happy is the safest way to maintain connection.")),
            Map.entry("relationship:trust", new Template(
                    "I tend to give people the benefit of the doubt. Trust comes naturally to me, even when experience suggests caution.",
                    "Most people are well-intentioned and deserve trust.")),
            Map.entry("relationship:distrust", new Template(
                    "I watch people carefully before I let them in. Something about me needs to know their intentions before I lower my guard.",
                    "People reveal their true nature through their actions, not their words.")),
            Map.entry("achievement:approach", new Template(
                    "I'm drawn to challenges. When I see something difficult, my instinct is to move toward it, not away.",
                    "Challenges are opportunities to prove capability.")),
            Map.entry("achievement:persist", new Template(
                    "I don't give up easily. When something blocks my progress, I tend to push harder rather than change direction.",
                    "Persistence through obstacles is how meaningful work gets done.")),
            Map.entry("achievement:withdraw", new Template(
                    "When the stakes feel too high, I find myself pulling back from performance situations. The risk of failure can feel paralysing.",
                    "Avoiding high-stakes evaluation protects against devastating failure.")),
            Map.entry("achievement:abandon", new Template(
                    "I've noticed I walk away from things when they get too hard. It's not laziness — it's a sense that the cost isn't worth it.",
                    "Knowing when to let go is as important as knowing when to persist.")),
            Map.entry("achievement:fight", new Template(
                    "When something blocks me, my first response is to push through it forcefully. I'd rather break a barrier than find a way around.",
                    "Direct confrontation with obstacles is the most efficient path forward.")),
            Map.entry("experience:explore", new Template(
                    "New and unfamiliar things pull my attention. I'm more drawn to novelty than to what I already know.",
                    "The unfamiliar holds more value than the familiar.")),
            Map.entry("experience:consolidate", new Template(
                    "I prefer to deepen what I already know rather than chase new things. Depth matters more to me than breadth.",
                    "Mastery of the known is more valuable than pursuit of the novel.")),
            Map.entry("experience:self_direct", new Template(
                    "I need to feel in control of my own direction. External constraints on my choices feel suffocating.",
                    "Autonomy over one's own path is essential to well-being.")),
            Map.entry("experience:comply", new Template(
                    "I tend to go along with what authority figures expect. It feels safer to follow the established path.",
                    "Following established authority provides structure and safety.")),
            Map.entry("experience:rebel", new Template(
                    "When someone tells me I can't do something, something in me wants to prove them wrong. External limits feel like a challenge.",
                    "External constraints on freedom must be resisted.")),
            Map.entry("experience:freeze", new Template(
                    "Under sudden pressure, I sometimes lock up entirely. My mind goes still and I can't act until the moment passes.",
                    "Extreme pressure can temporarily overwhelm the capacity to respond.")),
            Map.entry("experience:flight", new Template(
                    "My first instinct when things feel dangerous is to get away. I don't think about it — I just need space between me and the threat.",
                    "Distance from danger is the most reliable form of safety."))
    );

    // PROVENANCE(seed.template.fallback): unsourced — generic memory and belief used when no template matches; register.
    private static final Template FALLBACK = new Template(
            "I've come to understand something about how I respond in certain situations. It's a pattern I've noticed about myself over time.",
            "Self-awareness of one's own patterns is the foundation of growth.");

    @Override
    public List<SeedContentUnit> generate(List<SeedContentUnit> units) {
        var result = new ArrayList<SeedContentUnit>();
        for (var unit : units) {
            var key = unit.category() + ":" + unit.dominantAttractor();
            var template = TEMPLATES.get(key);
            if (template == null) {
                key = unit.seedDomain() + ":" + unit.dominantAttractor();
                template = TEMPLATES.getOrDefault(key, FALLBACK);
            }
            result.add(unit.withTexts(template.memory(), template.belief()));
        }
        return List.copyOf(result);
    }
}
