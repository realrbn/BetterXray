package dev.betterxray.command;

//? if neoforge && >=26.4 {
/*import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.MapCodec;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.commands.suggestions.SerializableCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.codec.StreamCodec;

/^*
 * NeoForge 26.4: client command suggestions must be vanilla {@code CustomSuggestion}s. NeoForge merges the
 * client command nodes into the suggestion tree on login (ClientCommandHandler.mergeServerCommands) and
 * unwraps every suggestion provider with {@code CustomSuggestion.unwrapOrThrow}; a plain lambda throws
 * there, which aborted the login packet (player without entity id, crash while extracting it). The
 * suggestions only read the local config, so they are computed on the client; the node is never sent
 * to a server and the type cannot be serialized.
 ^/
public record ClientSuggestion(Function<SuggestionsBuilder, CompletableFuture<Suggestions>> suggester)
        implements SerializableCustomSuggestion {
    private static final SerializableCustomSuggestion.Type<ClientSuggestion> TYPE = new SerializableCustomSuggestion.Type<>(
        MapCodec.unit(() -> { throw new UnsupportedOperationException("Client-only suggestion"); }),
        StreamCodec.of((buf, value) -> { throw new UnsupportedOperationException("Client-only suggestion"); },
            buf -> { throw new UnsupportedOperationException("Client-only suggestion"); }));

    @Override public SerializableCustomSuggestion.Type<ClientSuggestion> type() { return TYPE; }

    @Override public CompletableFuture<Suggestions> generate(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
        return suggester.apply(builder);
    }
}
*///?}
