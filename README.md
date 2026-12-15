# 🐾 Animal Pens Mod

## ✅ Optimize Your Farms & Reduce Lag!

Tired of lag caused by massive animal farms? **Animal Pens** lets you store animals in specialized **pens**, **aquariums** and **aviaries** while keeping full functionality!  
No more overcrowded barns - keep your animals neatly contained while still breeding, shearing, milking, and collecting drops like normal.

***

## 🎮 How It Works:

✔️ **Animal Cage & Container** – Capture land animals with the **Animal Cage** and water creatures with the **Animal Container**.  
✔️ **Feeding animals acts as breeding** – No need for free-roaming animals, just feed them inside their pen!  
✔️ **Most vanilla interactions**(1) are possible, including:  
    🗡️ _Animal farming_ for loot  
    ✂️ _Shearing sheep_  
    🥛 _Milking cows, mooshrooms, and goats_  
    🍄 _Collecting mushroom stew from mooshrooms_  
    🐝 _Bee pollen regeneration_  
    🐢 _Turtle scutes dropping based on settings_  
    🖌️ _Brush scutes from armadillo_  
    🧺 _Water bucket to pick up fishes or axolotls_

✔️ **Custom Interactions:**  
🔹 Chickens, Turtles and Sniffers – Use a bucket to collect eggs.  
🔹 Turtles – Drop **scutes** after feeding (configurable timing).  
🔹 Sniffers – Require a bowl to drop seeds.  
🔹 Fish Feeding – Fish eat **kelp & seagrass**, while other water creatures eat **fish**.  
🔹 Frogs – Drop **Frog Lights** when fed a Magma Cube.

✔️ **Variant Storage & Selection**  
    • Picking up an animal **saves its variant** inside the cage.  
    • Right-click an empty-handed pen to **view stored variants**.  
    • If _visual animal growing_ is enabled, you can adjust the display size of the animals.
    • You can adjust the minimal amount of animals that should be protected from killing.
    • You can toggle if animal pen/aquarium should be interactable only by you.

✔️ **Releasing animals** by crouch clicking on ground.  
✔️ Animal Pens, Aquariums and Aviaries can send **Redstone** signal with comparator.  
✔️ **Dispenser** can be used on Animal Pens, Aquariums and Aviaries with certain tools.

(1) Features not added:  
     Any animal transformation  
     Any animal interaction with other entities

***

## 🔧 Customizable Settings:

Adjust gameplay in the **mod’s configuration file** _\[config/animal\_pen\_config.json\]_, or in game with **ClothConfigAPI** (on Fabric through **Mod Menu**). You can tweak:

🗡️ **Attack cooldown** and **experience drops** when killing animals in pens.  
🔢 **Animal limit** per pen, aquarium and aviary.  
🎨 **Stored variants** – how many variants can be stored per item.  
📏 **Display** – mob size for each block, and optional growth with the animal count.  
🏆 **Advancements and statistics** from pen interactions.  
🚫 **Dispenser interactions** can be turned off.

The full list of options is on the [Wiki](https://github.com/BONNePlayground/AnimalPen/wiki/Configuration).

***

## 🔧 Data Driven Settings:

With **datapacks** you can:

*   Change which items can attack pens, aquariums and aviaries (`animal_pen:can_attack_pen`, `can_attack_aquarium`, `can_attack_aviary` item tags).
*   Change which mobs the Animal Cage, Water Animal Container and Bird Catcher can pick up (`animal_pen:animal_cage_pickable`, `water_mob_container_pickable`, `bird_catcher_pickable` entity tags).
*   Add, change or remove interactions for any animal.

Example: let **custom\_knife** and **modded\_dagger** attack animal pens.  
Path: `<your_datapack>/data/animal_pen/tags/item/can_attack_pen.json` (`tags/items/` before Minecraft 1.21)

```
{
  "replace": false,
  "values": [
    "mod1_id:custom_knife",
    "mod2_id:modded_dagger"
  ]
}
```

Tags, interaction files and more examples are on the [Wiki](https://github.com/BONNePlayground/AnimalPen/wiki).

🧩 **Mod developers:** add your own wood type pens, aquariums, aviaries and mob animations – see the [Wiki](https://github.com/BONNePlayground/AnimalPen/wiki/Mod-Developers).

***

## 📜 Commands:

Use these commands (permission level 1) to manage the mod:

💾 `/animal_pen reset` – Resets the config file to default values.  
🔄 `/animal_pen reload` – Reloads the config file without restarting the game. Datapack files (interactions, tags) reload with `/reload`.

***

## 🛠️ Requirements:

📌 **[Architectury API](https://modrinth.com/mod/architectury-api)** (Required on Minecraft 1.18.2 – 1.21.11, not needed from 26.1).  
📖 **[Patchouli](https://modrinth.com/mod/patchouli)** (Optional, adds an in-game guidebook).  
📖 **[ClothConfigAPI](https://modrinth.com/mod/cloth-config)** (Optional, adds config editing GUI).

***

## 🎨 Mod Artwork:

Credit to **Breadcrumb5550** for the mod’s blocks and items!
Credit to **Neentarts** for block decorations!

***

With **Animal Pens**, you can **reduce lag, keep your farms organized, and maintain full interactivity!**