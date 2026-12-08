# MedicinePlugin

Paper plugin that gives players a body: injuries, illnesses, hunger and thirst, treatment items and an unconscious state where teammates can save them.

## Features
- Injuries on body parts: bleeding, torn wounds, gunshots, fractures, dislocations, burns. Each one has severity levels that get worse or heal with time.
- Illnesses: poisoning and infection that grows from untreated wounds.
- Needs: satiety, hydration and energy. Low values cause hunger, dehydration and exhaustion; a well-fed player slowly heals. Replaces the vanilla hunger bar.
- Consequences: screen effects, slower movement, weaker attacks and mining, locked inventory slots, crawling with a broken leg.
- Lethal damage makes a player unconscious for two minutes. Another player can revive them with an adrenaline syringe or with bare hands before they bleed out.
- Treatment items: bandage, tourniquet, splint, antiseptic, antibiotics, ointment, antidote, suture kit, surgery kit, adrenaline and a medical kit.
- Everything keeps developing while a player is offline.
- Everything is configurable: conditions, stages, items and which damage causes which injury.
- Public API and events for other plugins, for example a weapon plugin that adds gunshot wounds.
- Optional client mod `Medicine` with a body diagram and meters; can be skipped.
- Messages in Russian and English.

## Requirements
- Paper 1.21.11, Java 21
- Optional: `PostEffectControlPlugin` 3.0.0+ (screen effects), `InventoryControlPlugin` 2.2.0+ (slot locks), `GSit` 3.8.0 (crawling and lying). A missing plugin only turns off its own feature.

## Installation
1. Put `MedicinePlugin-<version>.jar` into the `plugins` folder, together with the optional plugins you want.
2. Start the server; `plugins/MedicinePlugin/config.yml` is created.
3. Give administrators the `medicine.admin` permission.
4. Optionally put the `Medicine` mod on the clients.

## Commands
Everything below can be shortened with a player selector such as `@a`.

| Command | Permission | Description |
|---|---|---|
| `/medicine status [players]` | `medicine.use` (others: `medicine.manage`) | Show meters and conditions |
| `/medicine give <players> <treatment> [amount]` | `medicine.manage` | Give a treatment item |
| `/medicine apply <players> <condition> [part] [severity]` | `medicine.manage` | Add a condition |
| `/medicine cure <players> <condition\|all> [part]` | `medicine.manage` | Remove conditions |
| `/medicine need <players> <satiety\|hydration\|energy> <0..100>` | `medicine.manage` | Set a meter |
| `/medicine down <players>` | `medicine.manage` | Make players unconscious |
| `/medicine revive <players>` | `medicine.manage` | Bring players back |
| `/medicine clear <players>` | `medicine.manage` | Remove every condition and revive |
| `/medicine reload` | `medicine.reload` | Reload `config.yml` |

Body parts: `head`, `torso`, `left_arm`, `right_arm`, `left_leg`, `right_leg`, `body`.

## Permissions
| Permission | Default | Description |
|---|---|---|
| `medicine.use` | everyone | `/medicine status` for yourself |
| `medicine.treat` | everyone | Use treatment items on yourself and others |
| `medicine.manage` | op | Administrative commands |
| `medicine.reload` | op | Reload |
| `medicine.admin` | op | `manage` and `reload` |
| `medicine.bypass` | nobody | No conditions, no needs, no unconscious state |

## How treatment works
- Right click with a treatment item in the air to use it on yourself, right click on a player to treat them. Keep the item and stay close until the progress bar is full.
- A bandage handles light bleeding, a tourniquet heavy bleeding, a splint fractures, antibiotics infections, an antidote poison, a surgery kit bullets (not on yourself), a medical kit several injuries at once.
- To revive an unconscious player right click them with an adrenaline syringe or with an empty hand (about 8 seconds).
- Items are not craftable by default. Give them with `/medicine give`, or add them to loot tables and shops of other plugins.

## Configuration
`plugins/MedicinePlugin/config.yml`. The file is commented; the main parts:

| Section | Description |
|---|---|
| `settings` | language, save interval, offline progression, respawn values, vanilla hunger replacement |
| `needs` | meter drain, food and drink values, sleep restore |
| `unconscious` | health, bleed-out time, resuscitation time, screen effects |
| `conditions` | every condition with its stages, effects and spawn rules |
| `treatments` | every item: material, name, use time, what it cures |
| `injuries` | which damage causes which injury, with chances and severities |

Example: make bleeding lethal sooner by raising `damage-per-second` of its stages; make bandages stop heavy bleeding by changing `max-severity` in the `bandage` rule.

## Notes
- Screen effects use the effect names of PostEffectControlPlugin. Do not give the same effect to a player yourself while Medicine uses it.
- A player who would die while offline joins unconscious instead.
- Creative, spectator and `medicine.bypass` players are not affected.

---

# MedicinePlugin (RU)

Плагин Paper, который даёт игрокам тело: травмы, болезни, голод и жажду, предметы лечения и состояние «без сознания», в котором команда может спасти игрока.

## Возможности
- Травмы частей тела: кровотечение, рваные раны, пулевые ранения, переломы, вывихи, ожоги. У каждой есть степени тяжести, которые ухудшаются или заживают со временем.
- Болезни: отравление и инфекция, которая развивается из нелеченых ран.
- Потребности: сытость, жажда и энергия. Низкие значения вызывают голод, обезвоживание и истощение; сытый игрок медленно лечится. Заменяет ванильную шкалу голода.
- Последствия: экранные эффекты, замедление, слабые удары и добыча, заблокированные слоты инвентаря, ползание со сломанной ногой.
- Смертельный урон оставляет игрока без сознания на две минуты. Другой игрок может привести его в себя шприцем с адреналином или голыми руками, пока он не истёк кровью.
- Предметы лечения: бинт, жгут, шина, антисептик, антибиотики, мазь, противоядие, набор для швов, хирургический набор, адреналин и аптечка.
- Всё продолжает развиваться, пока игрок не в сети.
- Всё настраивается: состояния, стадии, предметы и то, какой урон вызывает какую травму.
- Публичный API и события для других плагинов, например для оружейного, который добавляет пулевые ранения.
- Необязательный клиентский мод `Medicine` со схемой тела и шкалами; его можно не ставить.
- Сообщения на русском и английском.

## Требования
- Paper 1.21.11, Java 21
- Необязательно: `PostEffectControlPlugin` 3.0.0+ (экранные эффекты), `InventoryControlPlugin` 2.2.0+ (блокировка слотов), `GSit` 3.8.0 (ползание и лежание). Отсутствующий плагин отключает только свою возможность.

## Установка
1. Положите `MedicinePlugin-<версия>.jar` в папку `plugins` вместе с нужными необязательными плагинами.
2. Запустите сервер: создастся `plugins/MedicinePlugin/config.yml`.
3. Выдайте администраторам право `medicine.admin`.
4. При желании поставьте мод `Medicine` на клиенты.

## Команды и права
Команды и права описаны выше; названия те же. Части тела: `head`, `torso`, `left_arm`, `right_arm`, `left_leg`, `right_leg`, `body`.

## Как работает лечение
- ПКМ предметом лечения в воздух лечит вас, ПКМ по игроку лечит его. Держите предмет и оставайтесь рядом, пока не заполнится полоса.
- Бинт убирает лёгкое кровотечение, жгут — сильное, шина — переломы, антибиотики — инфекции, противоядие — яд, хирургический набор — пули (на себе нельзя), аптечка — несколько травм сразу.
- Чтобы привести игрока в сознание, нажмите ПКМ по нему со шприцем адреналина или с пустой рукой (около 8 секунд).
- Предметы по умолчанию не крафтятся. Выдавайте их командой `/medicine give` или добавляйте в лут и магазины других плагинов.

## Настройка
`plugins/MedicinePlugin/config.yml`, файл снабжён комментариями. Разделы: `settings`, `needs`, `unconscious`, `conditions`, `treatments`, `injuries`.

## Примечания
- Экранные эффекты используют имена эффектов PostEffectControlPlugin. Не выдавайте игроку тот же эффект вручную, пока его использует Medicine.
- Игрок, который умер бы в офлайне, зайдёт без сознания.
- Креатив, наблюдатель и `medicine.bypass` не затрагиваются.
