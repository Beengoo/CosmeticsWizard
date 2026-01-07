# CosmeticsWizard

A modern Minecraft plugin that adds a custom hats system using Minecraft's item model feature. Works at the packet level to display hats visually while preserving actual armor functionality.

## Features

- **Custom Model Data Support**: Uses Minecraft's modern item model system
- **Packet-Level Rendering**: Hats are purely visual - real armor still provides protection
- **Folia Compatible**: Fully thread-safe and compatible with Folia's regionized multithreading
- **Permission-Based**: Control who can wear specific hats using Bukkit permissions
- **Easy Configuration**: Simple YAML configuration for adding new hats
- **Commands with Tab Completion**: Intuitive command system with full autocomplete
- **MiniMessage Support**: Rich text formatting for hat names and lore

## Requirements

- **Minecraft**: 1.21+ (Paper or Folia)
- **Java**: 21+
- **Dependencies**: ProtocolLib 5.3.0+

## Installation

1. Download ProtocolLib and place it in your `plugins/` folder
2. Download CosmeticsWizard and place it in your `plugins/` folder
3. Create your custom models in a resource pack
4. Configure hats in `plugins/CosmeticsWizard/config.yml`
5. Restart the server

## Configuration

Edit `plugins/CosmeticsWizard/config.yml`:

```yaml
hats:
  wizard_hat:
    item: "PAPER"                    # Base material
    item_model: "wizard_hat"         # Model namespace from resource pack
    item_name: "<gold>Wizard Hat</gold>"  # Display name (MiniMessage)
    item_lore:                       # Lore lines (MiniMessage)
      - "<gray>A mystical hat!</gray>"
```

### Configuration Options

- **item**: The base Minecraft material (default: PAPER)
- **item_model**: Namespace key matching your resource pack's item model
- **item_name**: Display name with MiniMessage formatting support
- **item_lore**: List of lore lines with MiniMessage formatting support

## Commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/hat equip <hat_id>` | Equip a hat | `cw.hat.<hat_id>` |
| `/hat remove` | Remove your current hat | - |
| `/hat list` | List all available hats | - |
| `/hat give <player> <hat_id>` | Give a hat item to a player | `cw.command.give` |

**Aliases**: `/hats`, `/cosmetic`

## Permissions

| Permission | Description | Default |
|------------|-------------|---------|
| `cw.hat.*` | Access to all hats | op |
| `cw.hat.<hat_id>` | Access to specific hat | - |
| `cw.command.give` | Give hats to other players | op |
| `cw.command.reload` | Reload configuration | op |

## How It Works

1. **Resource Pack**: You create custom 3D models and define them in your resource pack using Minecraft's item model system
2. **Configuration**: Define hats in the config with the model namespace that matches your resource pack
3. **Packet Interception**: When a player equips a hat, ProtocolLib intercepts equipment packets
4. **Visual Override**: The plugin replaces the helmet slot visually with your custom hat item
5. **Armor Preservation**: The actual helmet armor still provides protection - hats are purely cosmetic

## Creating Custom Hats

### 1. Create the Model

Create your 3D model using tools like Blockbench and export it as a Minecraft model.

### 2. Resource Pack Setup

In your resource pack, define the item model:

```json
{
  "model": {
    "type": "minecraft:model",
    "model": "custom:wizard_hat"
  }
}
```

### 3. Plugin Configuration

Add the hat to `config.yml`:

```yaml
hats:
  wizard_hat:
    item_model: "custom:wizard_hat"
    item_name: "<gold>Wizard Hat</gold>"
```

### 4. Set Permissions

Grant players permission to wear the hat:

```
/lp user <player> permission set cw.hat.wizard_hat true
```

Or grant all hats:

```
/lp group default permission set cw.hat.* true
```

## Building

```bash
./gradlew build
```

The compiled JAR will be in `build/libs/`

## Testing with Folia

```bash
./gradlew runFolia
```

## API Usage

Access the plugin API in your own plugins:

```java
CosmeticsWizard plugin = (CosmeticsWizard) Bukkit.getPluginManager().getPlugin("CosmeticsWizard");

// Get hat registry
HatRegistry registry = plugin.getHatRegistry();
Hat hat = registry.getOrNull("wizard_hat");

// Get player hat manager
PlayerHatManager manager = plugin.getHatManager();
manager.equipHat(player, hat);
```

## Technical Details

- **Thread Safety**: Uses `ConcurrentHashMap` for all registries to ensure Folia compatibility
- **Packet Manipulation**: Intercepts `ENTITY_EQUIPMENT` packets to override helmet rendering
- **Performance**: Minimal overhead - only processes packets for players with equipped hats
- **Compatibility**: Works with any armor piece - hats overlay without removing actual armor benefits

## Support

For issues, questions, or contributions, please visit the [GitHub repository](https://github.com/beengoo/CosmeticsWizard).

## License

This project is licensed under the MIT License.
