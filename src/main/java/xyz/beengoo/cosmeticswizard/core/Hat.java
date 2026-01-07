package xyz.beengoo.cosmeticswizard.core;

import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public final class Hat {

    private final String id;
    private final Material baseMaterial;
    private final String itemModel;
    private final @Nullable Component displayName;
    private final @Nullable List<Component> lore;

    private Hat(String id, Material baseMaterial, String itemModel, @Nullable Component displayName, @Nullable List<Component> lore) {
        this.id = Objects.requireNonNull(id, "id");
        this.baseMaterial = Objects.requireNonNull(baseMaterial, "baseMaterial");
        this.itemModel = Objects.requireNonNull(itemModel, "itemModel");
        this.displayName = displayName;
        this.lore = lore;
    }

    public @NotNull String getId() {
        return id;
    }
    public @NotNull Material getBaseMaterial() {
        return baseMaterial;
    }
    public @NotNull String getItemModel() {
        return itemModel;
    }
    public @Nullable Component getDisplayName() {
        return displayName;
    }

    public @Nullable List<Component> getLore() {
        return lore;
    }

    public @NotNull ItemStack toItemStack() {
        ItemStack item = new ItemStack(baseMaterial);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {

            if (displayName != null) {
                meta.displayName(displayName);
            }

            if (lore != null && !lore.isEmpty()) {
                meta.lore(lore);
            }
            item.setItemMeta(meta);
        }

        return item;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Hat hat = (Hat) o;
        return Objects.equals(id, hat.id)
                && baseMaterial == hat.baseMaterial
                && Objects.equals(itemModel, hat.itemModel);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, baseMaterial, itemModel);
    }

    @Override
    public String toString() {
        return "Hat{" +
                "id='" + id + '\'' +
                ", baseMaterial=" + baseMaterial +
                ", itemModel=" + itemModel +
                ", displayName=" + displayName +
                ", lore=" + lore +
                '}';
    }

    public static Builder builder(String id) {
        return new Builder(id);
    }

    public static class Builder {
        private final String id;
        private Material baseMaterial = Material.PAPER;
        private String itemModel;
        private Component displayName;
        private List<Component> lore;

        private Builder(String id) {
            this.id = Objects.requireNonNull(id, "id cannot be null");
        }

        public Builder baseMaterial(@NotNull Material material) {
            this.baseMaterial = Objects.requireNonNull(material, "material cannot be null");
            return this;
        }

        public Builder itemModel(@NotNull String model) {
            this.itemModel = Objects.requireNonNull(model, "model cannot be null");
            return this;
        }

        public Builder displayName(@Nullable Component name) {
            this.displayName = name;
            return this;
        }

        public Builder lore(@Nullable List<Component> lore) {
            this.lore = lore;
            return this;
        }

        public Hat build() {
            if (itemModel == null) {
                throw new IllegalStateException("itemModel must be set");
            }
            return new Hat(id, baseMaterial, itemModel, displayName, lore);
        }
    }
}