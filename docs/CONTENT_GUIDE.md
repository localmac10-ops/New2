# Content Guide (for human and agent authors)

All content is JSON under `content/`. Validate with:

```
python3 tools/content/build.py --validate --stats
```

Never copy text from recipe sites, books or apps. Write everything originally. Ingredient lists and
techniques are facts; wording must be yours. No brand names. No medical claims.

## Files

| Path | Content |
|---|---|
| `content/pack.json` | `{ "id": "core", "version": N, "title": "...", "notes": "..." }` bump version on every content change that ships |
| `content/ingredients/<group>.json` | list of ingredients |
| `content/countries.json` | list of countries |
| `content/cuisines.json` | list of cuisines |
| `content/recipes/<cuisine-id>.json` | `{ "cuisine": "<id>", "recipes": [ ... ] }` |
| `content/substitutions.json` | list of substitutions |
| `content/collections.json` | list of collections, generated: run `tools/content/make_collections.py` after adding recipes. Moving festivals (Eid, Diwali, Easter...) get dated windows for 2026-2030 from `MOVING` in that script; add years before 2030 runs out |
| `content/badges.json` | list of badges |
| `content/l10n/<lang>.json` or `content/l10n/<lang>/<part>.json` | translations (partial OK, English fallback); parts merge per id and field, a field translated in two parts is an error |

IDs: lowercase kebab or snake: `^[a-z0-9]+(?:[-_][a-z0-9]+)*$`. Ingredient ids use snake_case (`green_chili`),
recipe/cuisine ids use kebab-case (`butter-chicken`). Recipe ids are globally unique: prefer the dish name,
add a cuisine suffix only if two cuisines share a dish name (`biryani-hyderabadi`).

## Ingredient

```json
{
  "id": "cumin_seeds",
  "name": "Cumin seeds",
  "aka": ["jeera", "zeera"],
  "aisle": "spices",
  "tags": ["spice", "seed", "vrat_ok"],
  "allergens": [],
  "nutrition": {"kcal": 375, "protein": 17.8, "carbs": 44.2, "fat": 22.3, "fiber": 10.5, "sugar": 2.3, "sodium_mg": 168},
  "gramsPer": {"tsp": 2.1, "tbsp": 6.3},
  "price": {"INR": 400, "USD": 20},
  "staple": true
}
```

- `nutrition` per 100 g edible portion, from standard food-composition knowledge (USDA FoodData Central / Indian Food Composition Tables). Approximate is fine; must be plausible: kcal ≈ 4·protein + 4·carbs + 9·fat.
- `gramsPer` needed for every unit a recipe uses: `piece slice sprig handful` always explicit; volume (`tsp tbsp cup ml l`) derives from `cup`, `ml`, `tbsp` or `tsp` if any is given. Liquids: give `ml` (density, e.g. water 1.0, oil 0.92, milk 1.03).
- `price` = retail price per **1 kg** (or per litre for liquids) in INR and USD, rough 2026 averages.
- `aisle`: produce herbs dairy eggs meat seafood bakery grains pulses spices oils condiments baking nuts frozen canned beverages international other
- `tags` (drive diet rules): meat poultry fish seafood pork beef egg dairy honey gelatin alcohol root allium mushroom gluten grain pulse vrat_ok liquid whole sweetener fat spice herb fruit vegetable leafy nut seed soy fermented
  - `root`: underground veg excluded by Jain diet (potato, onion, garlic, carrot, beetroot, radish, fresh ginger, sweet potato, turmeric root, yam).
  - `allium`: onion family. `grain`: cereals/millets (excluded in vrat). `pulse`: lentils/beans.
  - `vrat_ok`: allowed in common Navratri fasting (potato, sweet potato, sabudana, kuttu, singhara, rajgira, samak rice, milk, curd, paneer, ghee, peanuts, most nuts, fruits, sendha namak, cumin, black pepper, green chili, coriander leaves, lemon, sugar, jaggery, cucumber, pumpkin, raw banana, arbi, coconut). Not vrat_ok: grains, pulses, onion, garlic, regular salt, turmeric, asafoetida, most other spices.
  - `whole`: countable item that should round to whole numbers when scaled (eggs, bay leaf).
  - `liquid`: show in ml/l in shopping list.
- `allergens`: gluten dairy egg peanut tree_nut soy fish shellfish sesame mustard celery sulphite lupin mollusc
- `staple`: true if most kitchens have it (salt, oil, sugar, water, common spices). Used by Pantry Mode.
- `aka`: alternative names, incl. Indian transliterations (jeera, haldi, dhaniya, aloo, pyaz) and US/UK variants (cilantro/coriander, eggplant/aubergine).

## Country

```json
{"code": "IN", "name": "India", "region": "Asia", "lat": 21.0, "lon": 78.0,
 "story": "2-3 sentences on the food culture. Factual, no invented dates or numbers."}
```
Regions: Africa, Americas, Asia, Europe, Middle East, Oceania.

## Cuisine

```json
{"id": "punjabi", "name": "Punjabi", "country": "IN", "region": "Punjab", "description": "1-2 sentences."}
```

## Recipe

```json
{
  "id": "jeera-rice",
  "title": "Jeera Rice",
  "country": "IN",
  "cuisine": "punjabi",
  "course": "side",
  "description": "One-line appetising summary.",
  "story": "1-3 sentences of food culture/history. No invented facts.",
  "servings": 4,
  "prepMin": 10,
  "cookMin": 20,
  "difficulty": 1,
  "spice": 0,
  "tags": ["one-pot", "quick", "kid-friendly"],
  "seasons": ["everyday"],
  "ingredients": [
    {"id": "basmati_rice", "qty": 1, "unit": "cup", "note": "rinsed, soaked 20 min"},
    {"id": "ghee", "qty": 1, "unit": "tbsp"},
    {"id": "cumin_seeds", "qty": 1, "unit": "tsp"},
    {"id": "water", "qty": 2, "unit": "cup"},
    {"id": "salt", "qty": 1, "unit": "to_taste"},
    {"id": "coriander_leaves", "qty": 1, "unit": "tbsp", "optional": true, "group": "To finish"}
  ],
  "steps": [
    {"text": "Heat ghee in a heavy pot over medium heat and add the cumin seeds."},
    {"text": "When the seeds sizzle, add the drained rice and stir gently for 1 minute."},
    {"text": "Add water and salt, bring to a boil, then cover and cook on the lowest heat for 12 minutes.", "timerSec": 720},
    {"text": "Rest covered for 5 minutes, fluff with a fork and garnish.", "timerSec": 300}
  ],
  "tips": ["Soaking the rice gives longer, separate grains."],
  "art": {"vessel": "bowl", "colors": ["#F3E5C0", "#8B5A2B", "#4C8C2B"]}
}
```

- `course`: breakfast main side soup salad snack dessert drink bread condiment
- `difficulty` 1 easy, 2 medium, 3 advanced. `spice` 0 none .. 3 hot.
- `units`: g kg ml l tsp tbsp cup piece pinch to_taste sprig slice handful. Use what a home cook uses;
  Indian recipes: cups/tsp/tbsp/pieces are fine. `to_taste` and `pinch` qty may be 1.
- Quantities must be realistic for the stated servings. Steps: 4-10, imperative, specific heat/time cues,
  doneness signs. Put `timerSec` on steps with a definite wait/cook time.
- `tags` (kebab-case, free vocabulary, reuse these): quick (<=30 min total), one-pot, kid-friendly, street-food,
  festive, comfort, healthy, high-protein, no-cook, make-ahead, grill, baked, fried, steamed, curry, rice, noodles,
  bread, soup, salad, sweet, breakfast, lunchbox, party, budget, leftover-friendly.
- `seasons` (kebab-case): everyday, summer, monsoon, winter, spring, autumn, diwali, holi, navratri, eid, ramadan,
  christmas, lunar-new-year, onam, pongal, durga-puja, ganesh-chaturthi, easter, thanksgiving, nowruz, raksha-bandhan, chhath.
- `art.vessel`: plate bowl glass cup pot pan tray board skewer leaf basket jar. `colors`: 2-3 hex of the dish's
  real colours, dominant first.
- Every ingredient id must exist in `content/ingredients/*.json`. If missing, add it to
  `content/ingredients/extra_<your-batch>.json` following the ingredient schema (check no other file has it first).

## Substitution

```json
{"id": "sub_buttermilk", "for": "buttermilk", "options": [
  {"text": "For 1 cup: 1 cup milk + 1 tbsp lemon juice or vinegar, rest 10 minutes.", "uses": ["milk", "lemon_juice"]}
]}
```

## Collection

```json
{"id": "diwali-sweets", "title": "Diwali Sweets", "description": "...", "recipes": ["..."], "window": {"from": "10-01", "to": "11-20"}}
```
`window` optional (MM-DD, may wrap year end).

## Badge

```json
{"id": "globetrotter-10", "title": "Globetrotter", "description": "Cook dishes from 10 countries.", "icon": "public",
 "rule": {"type": "countries", "n": 10}}
```
Rule types: countries cooks region(+`region`) streak cuisines diet(+`diet`) course(+`course`) favorites quiz.

## Translations `content/l10n/<lang>.json`

```json
{"ingredients": {"cumin_seeds": {"name": "जीरा", "aka": ["jeera"]}},
 "countries": {"IN": {"name": "भारत", "story": "..."}},
 "cuisines": {"punjabi": {"name": "पंजाबी", "description": "..."}},
 "recipes": {"jeera-rice": {"title": "जीरा राइस", "description": "...", "story": "...", "steps": ["...", "..."], "tips": ["..."]}},
 "substitutions": {"sub_buttermilk": {"options": ["..."]}},
 "collections": {"diwali-sweets": {"title": "...", "description": "..."}},
 "badges": {"globetrotter-10": {"title": "...", "description": "..."}}}
```
`steps`/`tips` arrays must have the same length as the English recipe.

## Cuisine list (ids are fixed)

| id | name | country | region |
|---|---|---|---|
| punjabi | Punjabi | IN | Punjab |
| mughlai | Mughlai | IN | Delhi |
| awadhi | Awadhi | IN | Lucknow |
| rajasthani | Rajasthani | IN | Rajasthan |
| gujarati | Gujarati | IN | Gujarat |
| maharashtrian | Maharashtrian | IN | Maharashtra |
| goan | Goan | IN | Goa |
| bengali | Bengali | IN | West Bengal |
| odia | Odia | IN | Odisha |
| bihari | Bihari | IN | Bihar |
| kashmiri | Kashmiri | IN | Kashmir |
| hyderabadi | Hyderabadi | IN | Telangana |
| andhra | Andhra | IN | Andhra Pradesh |
| tamil | Tamil | IN | Tamil Nadu |
| chettinad | Chettinad | IN | Tamil Nadu |
| kerala | Kerala | IN | Kerala |
| udupi | Udupi & Karnataka | IN | Karnataka |
| northeast-indian | Northeast Indian | IN | Northeast |
| sindhi | Sindhi | IN | Sindhi community |
| parsi | Parsi | IN | Parsi community |
| indo-chinese | Indo-Chinese | IN | Kolkata & Mumbai |
| indian-street | Indian Street Food | IN | Pan-India |
| pakistani | Pakistani | PK | |
| bangladeshi | Bangladeshi | BD | |
| sri-lankan | Sri Lankan | LK | |
| nepali | Nepali | NP | |
| afghan | Afghan | AF | |
| sichuan | Sichuan | CN | Sichuan |
| cantonese | Cantonese | CN | Guangdong |
| northern-chinese | Northern Chinese | CN | North China |
| japanese | Japanese | JP | |
| korean | Korean | KR | |
| taiwanese | Taiwanese | TW | |
| thai | Thai | TH | |
| vietnamese | Vietnamese | VN | |
| indonesian | Indonesian | ID | |
| malaysian | Malaysian | MY | |
| singaporean | Singaporean | SG | |
| filipino | Filipino | PH | |
| burmese | Burmese | MM | |
| cambodian | Cambodian | KH | |
| lebanese | Lebanese | LB | |
| turkish | Turkish | TR | |
| persian | Persian | IR | |
| syrian | Syrian | SY | |
| iraqi | Iraqi | IQ | |
| jordanian | Jordanian | JO | |
| yemeni | Yemeni | YE | |
| emirati | Emirati | AE | |
| moroccan | Moroccan | MA | |
| egyptian | Egyptian | EG | |
| tunisian | Tunisian | TN | |
| ethiopian | Ethiopian | ET | |
| nigerian | Nigerian | NG | |
| ghanaian | Ghanaian | GH | |
| senegalese | Senegalese | SN | |
| kenyan | Kenyan | KE | |
| south-african | South African | ZA | |
| italian | Italian | IT | |
| french | French | FR | |
| spanish | Spanish | ES | |
| portuguese | Portuguese | PT | |
| greek | Greek | GR | |
| german | German | DE | |
| british | British | GB | |
| irish | Irish | IE | |
| hungarian | Hungarian | HU | |
| polish | Polish | PL | |
| russian | Russian | RU | |
| ukrainian | Ukrainian | UA | |
| georgian | Georgian | GE | |
| nordic | Nordic | SE | Scandinavia |
| dutch | Dutch | NL | |
| belgian | Belgian | BE | |
| austrian | Austrian | AT | |
| swiss | Swiss | CH | |
| american | American | US | |
| southern-us | Southern US | US | American South |
| cajun-creole | Cajun & Creole | US | Louisiana |
| canadian | Canadian | CA | |
| mexican | Mexican | MX | |
| cuban | Cuban | CU | |
| jamaican | Jamaican | JM | |
| peruvian | Peruvian | PE | |
| brazilian | Brazilian | BR | |
| argentine | Argentine | AR | |
| colombian | Colombian | CO | |
| chilean | Chilean | CL | |
| venezuelan | Venezuelan | VE | |
| australian | Australian | AU | |
| new-zealand | New Zealand | NZ | |
| fijian | Fijian | FJ | |
