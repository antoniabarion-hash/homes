package br.homes;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class HomeGui {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final ClickCallback.Options OPTS = ClickCallback.Options.builder()
            .uses(ClickCallback.UNLIMITED_USES).lifetime(Duration.ofMinutes(10)).build();

    private final HomesPlugin plugin;
    private final List<Material> allItems;

    public HomeGui(HomesPlugin plugin) {
        this.plugin = plugin;
        this.allItems = Stream.of(Material.values())
                .filter(m -> !m.isLegacy() && m.isItem() && !m.isAir())
                .sorted(Comparator.comparing(HomeGui::pretty))
                .toList();
    }

    // ---------- helpers ----------

    private static String pretty(Material m) {
        String[] parts = m.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String s : parts) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(s.charAt(0))).append(s.substring(1));
        }
        return sb.toString();
    }

    private Component msg(String key, String name) {
        return MM.deserialize(plugin.getConfig().getString("messages." + key, key),
                Placeholder.unparsed("name", name));
    }

    private DialogAction action(BiConsumer<Player, DialogResponseView> c) {
        return DialogAction.customClick((view, audience) -> {
            if (audience instanceof Player p) c.accept(p, view);
        }, OPTS);
    }

    private ActionButton button(Component label, Component tooltip, int width, BiConsumer<Player, DialogResponseView> c) {
        ActionButton.Builder b = ActionButton.builder(label).width(width);
        if (tooltip != null) b.tooltip(tooltip);
        if (c != null) b.action(action(c));
        return b.build();
    }

    private ActionButton button(Component label, Component tooltip, int width, Consumer<Player> c) {
        return button(label, tooltip, width, (p, v) -> c.accept(p));
    }

    private DialogBody iconBody(Material icon, Component description) {
        var b = DialogBody.item(new ItemStack(icon));
        if (description != null) b.description(DialogBody.plainMessage(description));
        return b.build();
    }

    // ---------- tela 1: lista de casas (imagens 1 e 2) ----------

    public void openMain(Player p, boolean expanded) {
        UUID id = p.getUniqueId();
        int limit = plugin.limitFor(p);
        int max = plugin.maxSlots();
        int shown = expanded ? max : limit;

        List<ActionButton> buttons = new ArrayList<>();
        for (int i = 1; i <= shown; i++) {
            final int slot = i;
            if (i > limit) {
                Component tip = MM.deserialize(plugin.getConfig().getString("messages.locked-tooltip", ""));
                buttons.add(button(Component.text("Bloqueada", NamedTextColor.RED), tip, 150,
                        pl -> openMain(pl, true)));
                continue;
            }
            Home h = plugin.storage().get(id, slot);
            if (h == null) {
                buttons.add(button(Component.text("Nova casa", NamedTextColor.GRAY),
                        Component.text("Definir uma casa na sua posição atual"), 150, pl -> {
                            Home nh = Home.at(slot, pl.getLocation());
                            plugin.storage().save(pl.getUniqueId(), nh);
                            pl.sendMessage(msg("created", nh.name));
                            openMain(pl, expanded);
                        }));
            } else {
                buttons.add(button(Component.text(h.name), null, 150, pl -> openHome(pl, slot)));
            }
        }

        ActionButton exit = null;
        if (!expanded && max > limit) {
            buttons.add(button(Component.text("Mostrar mais"), null, 150, pl -> openMain(pl, true)));
        } else if (expanded) {
            exit = button(Component.text("Voltar"), null, 200, pl -> openMain(pl, false));
        }

        int columns = expanded ? 6 : Math.min(4, Math.max(1, buttons.size()));
        DialogBase base = DialogBase.builder(Component.text("Casas"))
                .body(List.of(iconBody(Material.WHITE_BED, null)))
                .build();
        final ActionButton exitF = exit;
        p.showDialog(Dialog.create(f -> f.empty().base(base)
                .type(DialogType.multiAction(buttons, exitF, columns))));
    }

    // ---------- tela 2: casa existente (imagem 3) ----------

    public void openHome(Player p, int slot) {
        UUID id = p.getUniqueId();
        Home h = plugin.storage().get(id, slot);
        if (h == null) { openMain(p, false); return; }

        Component changeIcon = Component.text("Clique para mudar o ícone", NamedTextColor.GRAY)
                .clickEvent(ClickEvent.callback(aud -> {
                    if (aud instanceof Player pl) openIcons(pl, slot, "", 0);
                }, OPTS));

        List<ActionButton> buttons = List.of(
                button(Component.text("Teleportar"), null, 150, pl -> {
                    Location l = h.toLocation();
                    if (l == null) { pl.sendMessage(msg("world-missing", h.name)); return; }
                    pl.teleportAsync(l);
                    pl.sendMessage(msg("teleported", h.name));
                }),
                button(Component.text("Renomear"), null, 150, pl -> openRename(pl, slot)),
                button(Component.text("Excluir", NamedTextColor.RED), null, 150, pl -> openDelete(pl, slot)),
                button(Component.text("Voltar"), null, 150, pl -> openMain(pl, false))
        );

        DialogBase base = DialogBase.builder(Component.text(h.name))
                .body(List.of(iconBody(h.icon, changeIcon)))
                .build();
        p.showDialog(Dialog.create(f -> f.empty().base(base)
                .type(DialogType.multiAction(buttons, null, 2))));
    }

    private void openRename(Player p, int slot) {
        Home h = plugin.storage().get(p.getUniqueId(), slot);
        if (h == null) { openMain(p, false); return; }
        DialogBase base = DialogBase.builder(Component.text("Renomear casa"))
                .inputs(List.of(DialogInput.text("name", Component.text("Novo nome"))
                        .initial(h.name).maxLength(24).width(300).build()))
                .build();
        ActionButton yes = button(Component.text("Salvar", NamedTextColor.GREEN), null, 150, (pl, view) -> {
            String n = view.getText("name");
            if (n != null && !n.isBlank()) {
                Home cur = plugin.storage().get(pl.getUniqueId(), slot);
                if (cur != null) {
                    cur.name = n.strip();
                    plugin.storage().save(pl.getUniqueId(), cur);
                    pl.sendMessage(msg("renamed", cur.name));
                }
            }
            openHome(pl, slot);
        });
        ActionButton no = button(Component.text("Cancelar"), null, 150, pl -> openHome(pl, slot));
        p.showDialog(Dialog.create(f -> f.empty().base(base).type(DialogType.confirmation(yes, no))));
    }

    private void openDelete(Player p, int slot) {
        Home h = plugin.storage().get(p.getUniqueId(), slot);
        if (h == null) { openMain(p, false); return; }
        DialogBase base = DialogBase.builder(Component.text("Excluir " + h.name + "?"))
                .body(List.of(DialogBody.plainMessage(Component.text("Essa ação não pode ser desfeita."))))
                .build();
        ActionButton yes = button(Component.text("Excluir", NamedTextColor.RED), null, 150, pl -> {
            plugin.storage().delete(pl.getUniqueId(), slot);
            pl.sendMessage(msg("deleted", h.name));
            openMain(pl, false);
        });
        ActionButton no = button(Component.text("Cancelar"), null, 150, pl -> openHome(pl, slot));
        p.showDialog(Dialog.create(f -> f.empty().base(base).type(DialogType.confirmation(yes, no))));
    }

    // ---------- tela 3: escolher ícone (imagem 4) ----------

    public void openIcons(Player p, int slot, String query, int page) {
        Home h = plugin.storage().get(p.getUniqueId(), slot);
        if (h == null) { openMain(p, false); return; }

        String q = query.toLowerCase(Locale.ROOT).trim().replace('_', ' ');
        List<Material> filtered = allItems.stream()
                .filter(m -> q.isEmpty() || pretty(m).toLowerCase(Locale.ROOT).contains(q))
                .toList();

        int pageSize = Math.max(3, plugin.getConfig().getInt("icon-page-size", 150));
        int pages = Math.max(1, (filtered.size() + pageSize - 1) / pageSize);
        int pg = Math.min(Math.max(0, page), pages - 1);

        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(button(Component.text("Pesquisar"), null, 200,
                (pl, view) -> openIcons(pl, slot, view.getText("query") == null ? "" : view.getText("query"), 0)));
        buttons.add(button(Component.text("Padrão"), null, 200, pl -> setIcon(pl, slot, Material.WHITE_BED)));
        buttons.add(button(Component.text("Voltar"), null, 200, pl -> openHome(pl, slot)));

        int from = pg * pageSize, to = Math.min(filtered.size(), from + pageSize);
        for (Material m : filtered.subList(from, to)) {
            buttons.add(button(Component.text(pretty(m)), null, 200, pl -> setIcon(pl, slot, m)));
        }
        if (pg > 0) buttons.add(button(Component.text("« Página anterior", NamedTextColor.YELLOW), null, 200,
                pl -> openIcons(pl, slot, query, pg - 1)));
        if (pg < pages - 1) buttons.add(button(Component.text("Próxima página »", NamedTextColor.YELLOW), null, 200,
                pl -> openIcons(pl, slot, query, pg + 1)));

        DialogBase base = DialogBase.builder(Component.text("Escolher ícone"))
                .body(List.of(iconBody(h.icon, Component.text("Página " + (pg + 1) + "/" + pages
                        + " • " + filtered.size() + " itens", NamedTextColor.GRAY))))
                .inputs(List.of(DialogInput.text("query", Component.text("Pesquisar"))
                        .initial(query).maxLength(40).width(500).build()))
                .build();
        p.showDialog(Dialog.create(f -> f.empty().base(base)
                .type(DialogType.multiAction(buttons, null, 3))));
    }

    private void setIcon(Player p, int slot, Material m) {
        Home h = plugin.storage().get(p.getUniqueId(), slot);
        if (h != null) {
            h.icon = m;
            plugin.storage().save(p.getUniqueId(), h);
        }
        openHome(p, slot);
    }
}
