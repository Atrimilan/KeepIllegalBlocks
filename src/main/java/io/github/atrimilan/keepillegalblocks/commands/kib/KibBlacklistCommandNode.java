package io.github.atrimilan.keepillegalblocks.commands.kib;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.github.atrimilan.keepillegalblocks.config.ConfigManager;
import io.github.atrimilan.keepillegalblocks.core.MaterialRegistry;
import io.github.atrimilan.keepillegalblocks.core.RegistryLoader;
import io.github.atrimilan.keepillegalblocks.models.MaterialGroup;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import org.bukkit.Material;
import org.bukkit.block.BlockState;

import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

public class KibBlacklistCommandNode extends AbstractKibCommandNode {

    private final ConfigManager configManager;
    private final RegistryLoader registryLoader;
    private final MaterialRegistry materialRegistry;

    private static final String MATERIAL_ARG = "material";

    public KibBlacklistCommandNode(ConfigManager configManager, RegistryLoader registryLoader,
                                   MaterialRegistry materialRegistry) {
        this.configManager = configManager;
        this.registryLoader = registryLoader;
        this.materialRegistry = materialRegistry;
    }

    /**
     * Build {@code /kib blacklist <interactable|reactive> <add|remove> <material>}
     *
     * @return A {@link LiteralCommandNode} of the command
     */
    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("blacklist") //
                .requires(ctx -> hasPermission(ctx, "kib.blacklist"))
                .then(this.buildBlacklistSubNode(MaterialGroup.INTERACTABLE))
                .then(this.buildBlacklistSubNode(MaterialGroup.REACTIVE));
    }

    private LiteralArgumentBuilder<CommandSourceStack> buildBlacklistSubNode(MaterialGroup materialGroup) {
        return Commands.literal(materialGroup.getName()) //
                .then(Commands.literal("add") //
                              .then(Commands.argument(MATERIAL_ARG, ArgumentTypes.blockState()) //
                                            .suggests(this.suggestBlacklistMaterials(materialGroup, true)) //
                                            .executes(ctx -> this.addToBlacklist(ctx, materialGroup))))
                .then(Commands.literal("remove") //
                              .then(Commands.argument(MATERIAL_ARG, ArgumentTypes.blockState()) //
                                            .suggests(this.suggestBlacklistMaterials(materialGroup, false)) //
                                            .executes(ctx -> this.removeFromBlacklist(ctx, materialGroup))));
    }

    /**
     * Suggest available material keys ({@code minecraft:xxx}) for the {@code blacklist} argument. Suggestions are
     * filtered by the typed text, like vanilla commands.
     *
     * @param group The {@link MaterialGroup} of the material blacklist to update
     * @param toAdd {@code true} to suggest classified materials that can be added to the blacklist,  {@code false} to
     *              suggest materials currently in the blacklist
     * @return A {@link SuggestionProvider} of the suggestion
     */
    private SuggestionProvider<CommandSourceStack> suggestBlacklistMaterials(MaterialGroup group, boolean toAdd) {
        return (ignored, builder) -> {
            String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);

            Stream<Material> materialsStream = toAdd ? classifiedMaterials(group) : blacklistedMaterials(group);
            materialsStream.map(mat -> mat.getKey().toString()) //
                    .filter(name -> name.contains(remaining)) //
                    .forEach(builder::suggest);

            return builder.buildFuture();
        };
    }

    private Stream<Material> classifiedMaterials(MaterialGroup group) {
        return (switch (group) {
            case REACTIVE -> materialRegistry.getAllReactiveMaterials();
            case INTERACTABLE -> materialRegistry.getAllInteractableMaterials();
        }).stream();
    }

    private Stream<Material> blacklistedMaterials(MaterialGroup group) {
        return configManager.getConfig().getBlacklistedMaterialsForGroup(group).stream() //
                .map(Material::matchMaterial) //
                .filter(Objects::nonNull);
    }

    private int addToBlacklist(CommandContext<CommandSourceStack> ctx, MaterialGroup group) {
        String material = ctx.getArgument(MATERIAL_ARG, BlockState.class).getBlockData().getMaterial().name();

        if (configManager.addToBlacklist(group, material)) {
            registryLoader.loadMaterialRegistry(configManager.getConfig()); // Reload material registry
            sendMessage(ctx, material + "<red> is now in the " + group.name().toLowerCase() + " blacklist");
        } else {
            sendMessage(ctx, material + "<yellow> is already in the " + group.name().toLowerCase() + " blacklist");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int removeFromBlacklist(CommandContext<CommandSourceStack> ctx, MaterialGroup group) {
        String material = ctx.getArgument(MATERIAL_ARG, BlockState.class).getBlockData().getMaterial().name();

        if (configManager.removeFromBlacklist(group, material)) {
            registryLoader.loadMaterialRegistry(configManager.getConfig()); // Reload material registry
            sendMessage(ctx, material + "<green> is no longer in the " + group.name().toLowerCase() + " blacklist");
        } else {
            sendMessage(ctx, material + "<yellow> is not in the " + group.name().toLowerCase() + " blacklist");
        }
        return Command.SINGLE_SUCCESS;
    }
}
