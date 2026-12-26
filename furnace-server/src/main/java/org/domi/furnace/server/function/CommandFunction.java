// 바닐라 1.20.1 CommandFunction — .mcfunction 한 개. 줄은 로드 시점에 파싱해 둔 항목 목록이다(매크로·줄 잇기는 1.20.2 부터라 없다).
package org.domi.furnace.server.function;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.Commands;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.ContextChain;
import org.domi.furnace.server.command.brigadier.ParseResults;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.exec.BuildContexts;
import org.domi.furnace.server.command.exec.UnboundEntryAction;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.CommandFunction")
public record CommandFunction(ResourceId id, List<UnboundEntryAction> entries) {

    /** 바닐라 fromLines: 주석·'/' 오류·파싱. 실패는 IllegalArgumentException. */
    public static CommandFunction fromLines(ResourceId id, CommandDispatcher<CommandSource> dispatcher, CommandSource compilationContext,
                                            List<String> lines) {
        List<UnboundEntryAction> entries = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = lines.get(i).trim();
            StringReader reader = new StringReader(line);
            if (!reader.canRead() || reader.peek() == '#') continue;
            if (reader.peek() == '/') {
                reader.skip();
                if (reader.peek() == '/') {
                    throw new IllegalArgumentException("Unknown or invalid command '" + line + "' on line " + lineNumber
                            + " (if you intended to make a comment, use '#' not '//')");
                }
                String name = reader.readUnquotedString();
                throw new IllegalArgumentException("Unknown or invalid command '" + line + "' on line " + lineNumber + " (did you mean '" + name
                        + "'? Do not use a preceding forwards slash.)");
            }
            try {
                entries.add(parseCommand(dispatcher, compilationContext, reader));
            } catch (CommandSyntaxException e) {
                throw new IllegalArgumentException("Whilst parsing command on line " + lineNumber + ": " + e.getMessage());
            }
        }
        return new CommandFunction(id, List.copyOf(entries));
    }

    /**
     * 바닐라: 파싱하고 남은 글자가 있으면 오류. 글자를 다 읽었어도 명령이 끝나지 않은 줄(예: {@code execute as @e})은 그대로 받아
     * 실행할 때 "unknown command" 가 된다(brigadier execute).
     */
    private static UnboundEntryAction parseCommand(CommandDispatcher<CommandSource> dispatcher, CommandSource source, StringReader reader)
            throws CommandSyntaxException {
        ParseResults<CommandSource> parse = dispatcher.parse(reader, source);
        Commands.validateParseResults(parse);
        Optional<ContextChain<CommandSource>> chain = ContextChain.tryFlatten(parse.getContext().build(reader.getString()));
        if (chain.isPresent()) return new BuildContexts.Unbound(reader.getString(), chain.get());
        CommandSyntaxException unknown = CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().createWithContext(parse.getReader());
        return new BuildContexts.Incomplete(reader.getString(), unknown);
    }
}
