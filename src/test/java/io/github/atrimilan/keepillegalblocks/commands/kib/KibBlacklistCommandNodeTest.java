package io.github.atrimilan.keepillegalblocks.commands.kib;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import io.github.atrimilan.keepillegalblocks.BukkitMockFactory;
import io.github.atrimilan.keepillegalblocks.config.Config;
import io.github.atrimilan.keepillegalblocks.config.ConfigManager;
import io.github.atrimilan.keepillegalblocks.core.MaterialRegistry;
import io.github.atrimilan.keepillegalblocks.core.RegistryLoader;
import io.github.atrimilan.keepillegalblocks.models.MaterialGroup;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KibBlacklistCommandNodeTest {

    @InjectMocks
    private KibBlacklistCommandNode kibBlacklistCommandNode;

    @Mock
    private CommandContext<CommandSourceStack> ctx;

    @Mock
    private CommandSourceStack source;

    @Mock
    private CommandSender sender;

    @Mock
    private RegistryLoader registryLoader;

    @Mock
    private MaterialRegistry materialRegistry;

    @Mock
    private ConfigManager configManager;

    private MockedStatic<ArgumentTypes> mockedArgumentTypes;

    @BeforeEach
    void setUp() {
        lenient().when(ctx.getSource()).thenReturn(source);
        lenient().when(source.getSender()).thenReturn(sender);
        mockedArgumentTypes = mockStatic(ArgumentTypes.class);
        mockedArgumentTypes.when(ArgumentTypes::blockState).thenReturn(mock(ArgumentType.class));
    }

    @AfterEach
    void tearDown() {
        if (mockedArgumentTypes != null) mockedArgumentTypes.close();
    }

    @ParameterizedTest
    @EnumSource(value = MaterialGroup.class)
    void shouldBuild(MaterialGroup materialGroup) {
        LiteralArgumentBuilder<CommandSourceStack> node = kibBlacklistCommandNode.build();
        assertEquals("blacklist", node.getLiteral());
        assertNull(node.getCommand());

        CommandNode<CommandSourceStack> materialGroupNode = node.build().getChild(materialGroup.getName());
        assertNotNull(materialGroupNode);
        assertNull(materialGroupNode.getCommand());

        CommandNode<CommandSourceStack> addNode = materialGroupNode.getChild("add");
        assertNotNull(addNode);
        assertNull(addNode.getCommand());

        CommandNode<CommandSourceStack> addMaterialNode = addNode.getChild("material");
        assertNotNull(addMaterialNode);
        assertNotNull(addMaterialNode.getCommand());
        assertNotNull(((ArgumentCommandNode<CommandSourceStack, ?>) addMaterialNode).getCustomSuggestions());

        CommandNode<CommandSourceStack> removeNode = materialGroupNode.getChild("remove");
        assertNotNull(removeNode);
        assertNull(removeNode.getCommand());

        CommandNode<CommandSourceStack> removeMaterialNode = removeNode.getChild("material");
        assertNotNull(removeMaterialNode);
        assertNotNull(removeMaterialNode.getCommand());
        assertNotNull(((ArgumentCommandNode<CommandSourceStack, ?>) removeMaterialNode).getCustomSuggestions());

        when(sender.hasPermission("kib.blacklist")).thenReturn(false);
        assertFalse(node.getRequirement().test(source));

        when(sender.hasPermission("kib.blacklist")).thenReturn(true);
        assertTrue(node.getRequirement().test(source));
    }

    @ParameterizedTest
    @EnumSource(value = MaterialGroup.class)
    void shouldSuggestClassifiedMaterialsWhenAddingToBlacklist(MaterialGroup group) throws Exception {
        Material matchingMaterial = switch (group) {
            case REACTIVE -> Material.RED_BED;
            case INTERACTABLE -> Material.SPRUCE_DOOR;
        };
        String playerInput = matchingMaterial.getKey().getKey().substring(0, 3).toUpperCase(); // Simulate partial input
        Set<Material> classifiedMaterials = Set.of(matchingMaterial, Material.STONE_BUTTON);

        switch (group) {
            case REACTIVE -> when(materialRegistry.getAllReactiveMaterials()).thenReturn(classifiedMaterials);
            case INTERACTABLE -> when(materialRegistry.getAllInteractableMaterials()).thenReturn(classifiedMaterials);
        }

        assertEquals(List.of(matchingMaterial.getKey().toString()), getSuggestions(group, "add", playerInput));
    }

    @ParameterizedTest
    @EnumSource(value = MaterialGroup.class)
    void shouldSuggestBlacklistedMaterialsWhenRemovingFromBlacklist(MaterialGroup group) throws Exception {
        var blacklists = Map.of(group, Set.of(Material.SPRUCE_DOOR.name(), "INVALID_MATERIAL"));
        var config = new Config(false, 0, false, false, blacklists, Map.of());
        when(configManager.getConfig()).thenReturn(config);

        var expectedSuggestions = List.of(Material.SPRUCE_DOOR.getKey().toString());
        var actualSuggestions = getSuggestions(group, "remove", "PRuc"); // Partial input for SPRUCE_DOOR
        assertEquals(expectedSuggestions, actualSuggestions);
    }

    private List<String> getSuggestions(MaterialGroup group, String action, String playerInput) throws Exception {
        CommandNode<CommandSourceStack> node = kibBlacklistCommandNode.build().build().getChild(group.getName())
                .getChild(action).getChild("material");

        return ((ArgumentCommandNode<CommandSourceStack, ?>) node).getCustomSuggestions()
                .getSuggestions(ctx, new SuggestionsBuilder(playerInput, 0)).join().getList().stream()
                .map(Suggestion::getText).toList();
    }

    @ParameterizedTest
    @EnumSource(MaterialGroup.class)
    void shouldAddToBlacklist(MaterialGroup group) throws Exception {
        Material material = Material.OAK_DOOR;
        BlockState blockState = BukkitMockFactory.mockBlockState(material);
        when(ctx.getArgument(eq("material"), any())).thenReturn(blockState);

        when(configManager.addToBlacklist(group, material.name())).thenReturn(true);

        CommandNode<CommandSourceStack> node = kibBlacklistCommandNode.build().build().getChild(group.getName())
                .getChild("add").getChild("material");
        int result = node.getCommand().run(ctx);

        assertEquals(Command.SINGLE_SUCCESS, result);
        verify(configManager, times(1)).addToBlacklist(group, material.name());
        verify(registryLoader, times(1)).loadMaterialRegistry(configManager.getConfig());
        verify(sender, times(1)).sendMessage(any(Component.class));
    }

    @ParameterizedTest
    @EnumSource(MaterialGroup.class)
    void shouldNotAddToBlacklistWhenAlreadyPresent(MaterialGroup group) throws Exception {
        Material material = Material.OAK_DOOR;
        BlockState blockState = BukkitMockFactory.mockBlockState(material);
        when(ctx.getArgument(eq("material"), any())).thenReturn(blockState);

        when(configManager.addToBlacklist(group, material.name())).thenReturn(false);

        CommandNode<CommandSourceStack> node = kibBlacklistCommandNode.build().build().getChild(group.getName())
                .getChild("add").getChild("material");
        int result = node.getCommand().run(ctx);

        assertEquals(Command.SINGLE_SUCCESS, result);
        verify(configManager, times(1)).addToBlacklist(group, material.name());
        verify(registryLoader, never()).loadMaterialRegistry(configManager.getConfig());
        verify(sender, times(1)).sendMessage(any(Component.class));
    }


    @ParameterizedTest
    @EnumSource(MaterialGroup.class)
    void shouldRemoveFromBlacklist(MaterialGroup group) throws Exception {
        Material material = Material.OAK_DOOR;
        BlockState blockState = BukkitMockFactory.mockBlockState(material);
        when(ctx.getArgument(eq("material"), any())).thenReturn(blockState);

        when(configManager.removeFromBlacklist(group, material.name())).thenReturn(true);

        CommandNode<CommandSourceStack> node = kibBlacklistCommandNode.build().build().getChild(group.getName())
                .getChild("remove").getChild("material");
        int result = node.getCommand().run(ctx);

        assertEquals(Command.SINGLE_SUCCESS, result);
        verify(configManager, times(1)).removeFromBlacklist(group, material.name());
        verify(registryLoader, times(1)).loadMaterialRegistry(configManager.getConfig());
        verify(sender, times(1)).sendMessage(any(Component.class));
    }

    @ParameterizedTest
    @EnumSource(MaterialGroup.class)
    void shouldNotRemoveFromBlacklistWhenAlreadyPresent(MaterialGroup group) throws Exception {
        Material material = Material.OAK_DOOR;
        BlockState blockState = BukkitMockFactory.mockBlockState(material);
        when(ctx.getArgument(eq("material"), any())).thenReturn(blockState);

        when(configManager.removeFromBlacklist(group, material.name())).thenReturn(false);

        CommandNode<CommandSourceStack> node = kibBlacklistCommandNode.build().build().getChild(group.getName())
                .getChild("remove").getChild("material");
        int result = node.getCommand().run(ctx);

        assertEquals(Command.SINGLE_SUCCESS, result);
        verify(configManager, times(1)).removeFromBlacklist(group, material.name());
        verify(registryLoader, never()).loadMaterialRegistry(configManager.getConfig());
        verify(sender, times(1)).sendMessage(any(Component.class));
    }
}
