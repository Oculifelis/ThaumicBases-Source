# Thaumaturgic Bases on NeoForge 1.21.1

This folder builds Thaumaturgic Bases for Minecraft 1.21.1 (NeoForge 21.1, Thaumaturge 1.1.0 for 1.21.1). The main
NeoForge 26.1.2 build at the repository root is the reference: same mod id, version, values and behaviour.

## Where things come from
- Java: `src/main/java`, a copy of the 26.1.2 sources moved to the 1.21.1 APIs.
- Resources: `src/main/resources` is written by `tools/gen_data.py`, which runs `tools/tbgen/to_1211.py` last. That step copies
  the 26.1.2 output and rewrites it into 1.21.1 formats. Never edit the files there by hand; change the generator.
- Checks: `python tools/check_assets.py 1.21.1` and `python neoforge-1.21.1/tools/javac_check.py [main|verification]`.

## Changed form, same result
- Falling leaves: 1.21.1 leaves have no leaf-particle option, so `TBLeavesBlock.animateTick` drops a leaf from the underside
  (chance 0.01, only with no full face below), tinted with the 26.1.2 colours. With Vanilla Backport installed it uses that
  mod's `minecraft:tinted_leaves`; without it, TB's own `thaumaturgicbases:falling_leaf` (`TBParticles`, `FallingLeafParticle`,
  the same fall and swirl, sprites written by `to_1211.py`).
- `minecraft:creaking` in the `thaumaturgicbases:fears_fire` entity tag is an optional entry (`"required": false`). Vanilla
  Backport 1.1.7.10 registers the creaking as `minecraft:creaking`, so it counts when that mod is present.
- Item models: 1.21.1 has no `items/` definitions. Each item uses `models/item/<id>.json`; switching models are overrides:
  - casting bracelets and Knose fragments: `custom_model_data` numbers (case order of the 26.1.2 select, from 1) in place of
    the strings, in recipes, loot tables and models alike;
  - node focus: the `thaumaturgicbases:node_focus` item property, registered in `TBClient`;
  - thauminite compass: the vanilla `angle` property, pointing at the lodestone when tracked.
- Armour: the `equipment` assets become `textures/models/armor/<name>_layer_1/2.png`, with the materials in `TBMaterials`.
- Thauminite trim material: `override_armor_materials`, `ingredient`, and `item_model_index` 0.05 (below every vanilla
  material, so armour icons keep their untrimmed look as on 26.1.2). Trim atlas paths use `trims/models/armor/`.
- Recipe ingredients use the 1.21.1 object form (`item`, `tag`, `type`).
- Crop and stem soil tags: the 26.1.2 `supports_crops` / `supports_melon_stem` tags become `minecraft:farmland`, and
  `supports_melon_stem_fruit` becomes farmland plus `#minecraft:dirt`, the blocks 1.21.1 checks itself. The Redlon stem
  growth step is written out in `RedlonStemBlock` / `RedlonAttachedStemBlock`.
- Trees: 1.21.1 tree features need a dirt provider. The nether and ender trees had an empty `below_trunk_provider`, so
  `TBSaplingBlock` puts the original soil back when the tree turns it to dirt.
- Caster's Gauntlet compat (optional, Caster's Gauntlet 1.3.0+ for 1.21.1, compiled against
  `libs/casters_gauntlet-1.21.1-1.3.0.jar`): the same `compat/castersgauntlet` classes, reading the gauntlet parts through
  their `cap()` / `rod()` getters and the cap and rod registries through `TTWandParts.CAPS` / `RODS`. The assembly
  recipes it writes use 1.21.1 ingredient objects. `to_1211.py` converts the `casters_gauntlet_compat` pack like the main resources and
  gives it a `pack.mcmeta` with `pack_format` 34 and `supported_formats` 34 to 48.
- GameTests use the 1.21.1 `@GameTestHolder` form; the asset check reads `models/item` in place of `items/`.
- Ukulele: 1.21.1 sets arm positions after arm poses and has no player render state, so `PlayerModelMixin` poses the arms
  and `PlayerItemInHandLayerMixin` hides held items while a song plays. The held model is a `BlockEntityWithoutLevelRenderer`;
  `to_1211.py` turns the display-context select into `neoforge:separate_transforms`.
- Revolver and musket: the frame component picks the model through the `thaumaturgicbases:frame` item property
  (`TBClient.FRAME_MODELS`, the order of the 26.1.2 cases). Element `light_emission` is NeoForge's `neoforge_data` light. The
  arm poses are enum extensions in the 1.21.1 constructor form.
- Crimson Lancet: a `SwordItem` with a diamond tier and 1200 uses. Its held model and flat icon are `neoforge:separate_transforms`.
- Smithing recipes use 1.21.1 ingredient objects for `template`, `base` and `addition`, and inside `neoforge:difference`.
- Crystal lamps: the 26.1.2 blockstate model `thaumaturgicbases:connected_lamp` becomes a block model
  `models/block/connected/<lamp>.json` with that name as its `loader`; `client/ConnectedLampModel` is a geometry loader whose
  baked model works out each face quarter's tile in `getModelData` when the chunk is built. Same tiles and joining rules.
- Overchanter item: a `BlockEntityRenderer` drawing through `ItemRenderer.renderStatic`. Node Manipulator focus colour: a
  `RegisterColorHandlersEvent.Block` colour for tint index 0.
- 3D thauminite armour and bloody robes: `GeoArmor` returns its suit model from `getHumanoidArmorModel` and copies the
  wearer's pose into it; `HumanoidArmorLayerMixin` draws a suit model with the suit texture and then its glow at full
  brightness, in place of the layer's own draw, so the glow shows only where the armour shows. Babies keep the flat layers.
- Herobrine's Scythe: the same Fundamentum scythe tag and spec, with Fundamentum 2.1.0+ for 1.21.1 required.
- Items with a flat icon and a held model in one `display_context` case (Herobrine's Scythe, pipes) are
  `neoforge:separate_transforms`, with every context of the case using the flat model.
- Thauminite and void metal spears: 1.21.1 has no vanilla spears, so `item/SpearItem` is a tiered item with the 26.1.2
  spear's jab damage and speed and one use lost per hit. `to_1211.py` moves the spear tag to `#fundamentum:spears`, writes
  the vanilla held-spear display into the held model and sets the spear throws to `sneak: false`, since there is no charge
  attack to share the use key with. Holding use and letting go throws the spear.
- The `on_shelf` display context is newer than 1.21.1 and is left out of `separate_transforms`.
- The mixin list is in `src/main/templates/thaumaturgicbases.mixins.json`.
- Iron's Arms 'n' Artifice support: built against IAA 1.21.1-1.1.1 (same modifiers, effects and gun tag as on 26.1.2),
  compile only. The shooter's IAA attributes are not read on 1.21.1. The modifier crafting recipe uses the 1.21.1
  `CustomRecipe` API, and the fitted modifier list is saved as a string list in `minecraft:custom_data`.
