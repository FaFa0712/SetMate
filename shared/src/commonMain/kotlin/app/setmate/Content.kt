package app.setmate

// The app's fixed content: exercise guides, foods, quotes and terms.

// ---- Exercise guide: tap an exercise for its animation and form tips ----
class Guide(val keys: List<String>, val name: String, val tips: List<String>)

val GUIDES = listOf(
    Guide(listOf("incline dumbbell press"), "Incline dumbbell press", listOf(
        "Set the bench to about 30–45° with your back flat against the pad and feet planted.",
        "Start with the dumbbells over your shoulders, palms facing forward.",
        "Lower until your elbows are just below shoulder height, then press up and slightly together.",
        "Keep your wrists straight and your shoulders down, away from your ears.",
    )),
    Guide(listOf("bench press"), "Bench press", listOf(
        "Lie with your eyes under the bar, feet flat on the floor, shoulder blades pulled back and down.",
        "Grip slightly wider than your shoulders, with wrists stacked over your elbows.",
        "Lower the bar under control to mid-chest, elbows about 45° from your body.",
        "Press up until your arms are straight. Don’t bounce the bar off your chest.",
        "Use a spotter on heavy sets.",
    )),
    Guide(listOf("overhead press", "shoulder press"), "Overhead press", listOf(
        "Stand tall, feet hip-width apart, glutes and abs tight.",
        "Start with the weight at your collarbone and forearms vertical.",
        "Press straight up until your arms are locked out over your shoulders.",
        "Don’t lean back or arch your lower back. Lower the weight if you start to.",
    )),
    Guide(listOf("lateral raise"), "Lateral raise", listOf(
        "Use light weights and keep a soft bend in your elbows.",
        "Lift out to the sides until your arms reach shoulder height, no higher.",
        "Lead with your elbows, not your hands, and don’t shrug.",
        "Lower slowly over about three seconds.",
    )),
    Guide(listOf("triceps pushdown", "tricep pushdown"), "Triceps pushdown", listOf(
        "Pin your elbows to your sides. Only your forearms should move.",
        "Push down until your arms are straight, squeeze, then come back up to a 90° bend.",
        "Stand tall with a slight forward lean and don’t swing your body.",
    )),
    Guide(listOf("goblet squat"), "Goblet squat", listOf(
        "Hold one dumbbell against your chest with your elbows pointing down.",
        "Feet shoulder-width apart, toes slightly out, core braced.",
        "Sit down between your knees, keeping your chest up and heels flat.",
        "Go as deep as you can with a neutral spine, then drive up through your whole foot.",
    )),
    Guide(listOf("romanian deadlift"), "Romanian deadlift", listOf(
        "Keep a soft bend in your knees and the bar close to your legs the whole time.",
        "Push your hips back as if closing a door behind you, with a long, neutral spine.",
        "Lower until you feel a stretch in your hamstrings, then squeeze your glutes to stand.",
        "Don’t round your back. Stop the lowering when it starts to.",
    )),
    Guide(listOf("lunge"), "Lunge", listOf(
        "Take a long step so your front shin stays close to vertical.",
        "Drop straight down until your back knee almost touches the floor.",
        "Keep your torso tall and your front heel planted.",
        "Push through the front foot to bring your back leg forward.",
    )),
    Guide(listOf("leg press"), "Leg press", listOf(
        "Place your feet shoulder-width apart, with your hips and lower back pressed into the seat.",
        "Lower until your knees reach about 90° without letting your hips curl off the seat.",
        "Press through your whole foot and stop just short of locking your knees.",
        "Keep your knees tracking over your toes.",
    )),
    Guide(listOf("calf raise"), "Calf raise", listOf(
        "Stand with the balls of your feet on a step and your heels free.",
        "Rise as high as you can and pause for a moment at the top.",
        "Lower slowly until you feel a stretch, using the full range.",
        "Keep your knees nearly straight.",
    )),
    Guide(listOf("pull-up", "pull up", "chin-up"), "Pull-up", listOf(
        "Start from a full hang with your shoulders pulled down, away from your ears.",
        "Begin by pulling your shoulder blades down, then drive your elbows toward your ribs.",
        "Bring your chin over the bar without swinging.",
        "Lower slowly until your arms are straight again.",
    )),
    Guide(listOf("seated cable row", "cable row"), "Seated cable row", listOf(
        "Sit tall with a slight bend in your knees and your chest proud.",
        "Pull the handle toward your lower ribs, leading with your elbows.",
        "Squeeze your shoulder blades together, pause, then return slowly.",
        "Don’t rock your torso back to move the weight.",
    )),
    Guide(listOf("face pull"), "Face pull", listOf(
        "Set the cable at about face height with a rope attachment.",
        "Pull toward your face, splitting the rope, with your elbows high and wide.",
        "Squeeze your upper back and keep your ribs down.",
        "Use a light weight and keep every rep controlled.",
    )),
    Guide(listOf("dead bug"), "Dead bug", listOf(
        "Lie on your back with your arms straight up and your knees bent at 90° over your hips.",
        "Press your lower back into the floor and keep it there.",
        "Slowly lower the opposite arm and leg, return, then switch sides.",
        "Only go as far as your back stays flat, and breathe out as you extend.",
    )),
    Guide(listOf("plank"), "Plank", listOf(
        "Place your forearms on the floor with your elbows right under your shoulders.",
        "Make one straight line from head to heels, squeezing your glutes and abs.",
        "Don’t let your hips sag or pike up.",
        "Breathe steadily and stop when your form breaks down.",
    )),
)

val GENERAL_TIPS = listOf(
    "Warm up with a lighter set first.",
    "Control the weight on the way down and don’t drop it.",
    "Breathe out as you push or pull, and in as you return.",
    "Stop if you feel sharp pain, and ask a coach to check your form.",
)

val COMMON_EXERCISES = listOf(
    "Back squat", "Front squat", "Bulgarian split squat", "Hack squat", "Deadlift",
    "Sumo deadlift", "Hip thrust", "Glute bridge", "Leg extension", "Lying leg curl",
    "Seated leg curl", "Hip abduction", "Step-up", "Box jump", "Push-up", "Dips",
    "Chest fly", "Cable fly", "Pec deck", "Decline bench press", "Dumbbell bench press",
    "Arnold press", "Front raise", "Reverse fly", "Upright row", "Shrugs", "Barbell row",
    "Dumbbell row", "T-bar row", "Lat pulldown", "Chin-up", "Bicep curl", "Hammer curl",
    "Preacher curl", "Skull crushers", "Overhead triceps extension", "Cable kickback",
    "Kettlebell swing", "Farmer’s walk", "Russian twist", "Crunches", "Hanging leg raise",
    "Side plank", "Mountain climbers", "Burpees", "Battle ropes", "Rowing machine",
    "Treadmill running", "Stationary bike", "Stair climber", "Jump rope",
)

/** Body parts people can tag as "go easy if you have an injury in". */
val BODY_PARTS = listOf("Lower back", "Knees", "Shoulders", "Wrists", "Neck", "Elbows", "Hips", "Ankles")

/** Reactions on posts, stored as these emoji (same as earlier versions). */
enum class Reaction(val emoji: String, val label: String) { Strong("💪", "Strong"), Fire("🔥", "Fire"), Respect("👏", "Respect") }

/** Profile measurements: key, label, unit. */
val MEASUREMENTS = listOf(
    Triple("height", "Height", "cm"), Triple("weight", "Weight", "kg"), Triple("chest", "Chest", "cm"),
    Triple("waist", "Waist", "cm"), Triple("arms", "Arms", "cm"), Triple("thighs", "Thighs", "cm"),
)

// ---- Foods: values per 100 g (or 100 ml); pc = grams in one piece ----
// (The names of foods from earlier versions stay exactly as they were: "Recent" finds them by name.)
data class Food(val n: String, val kcal: Double, val p: Double, val c: Double, val f: Double, val pc: Int? = null, val pn: String? = null, val u: String = "g", val cat: String = "")

private fun group(cat: String, vararg foods: Food) = foods.map { it.copy(cat = cat) }

val FOODS = group(
    "Meat and fish",
    Food("Chicken breast (cooked)", 165.0, 31.0, 0.0, 3.6),
    Food("Chicken thigh (cooked, no skin)", 209.0, 26.0, 0.0, 10.9),
    Food("Turkey breast (cooked)", 135.0, 30.0, 0.0, 1.0),
    Food("Lean beef mince 5% (cooked)", 176.0, 26.0, 0.0, 8.0),
    Food("Beef steak (cooked)", 200.0, 29.0, 0.0, 9.0, 200, "steak"),
    Food("Pork tenderloin (cooked)", 143.0, 26.0, 0.0, 3.5),
    Food("Ham (sliced)", 145.0, 21.0, 1.5, 6.0, 15, "slice"),
    Food("Bacon (cooked)", 541.0, 37.0, 1.4, 42.0, 8, "rasher"),
    Food("Salmon (cooked)", 208.0, 20.0, 0.0, 13.0, 125, "fillet"),
    Food("Cod (cooked)", 105.0, 23.0, 0.0, 0.9, 150, "fillet"),
    Food("Tuna (canned in water)", 116.0, 26.0, 0.0, 1.0, 112, "can"),
    Food("Sardines (canned in oil, drained)", 208.0, 25.0, 0.0, 11.5, 90, "can"),
    Food("Shrimp (cooked)", 99.0, 24.0, 0.2, 0.3),
) + group(
    "Eggs and dairy",
    Food("Eggs", 143.0, 12.6, 0.7, 9.5, 50, "egg"),
    Food("Egg whites", 52.0, 11.0, 0.7, 0.2),
    Food("Greek yogurt 0%", 59.0, 10.0, 3.6, 0.4, 170, "pot"),
    Food("Greek yogurt (full fat)", 97.0, 9.0, 3.9, 5.0, 170, "pot"),
    Food("Plain yogurt 3.5%", 61.0, 3.5, 4.7, 3.3, 150, "pot"),
    Food("Skyr", 63.0, 11.0, 4.0, 0.2, 150, "pot"),
    Food("Quark (low fat)", 67.0, 12.0, 4.0, 0.2),
    Food("Cottage cheese", 98.0, 11.0, 3.4, 4.3),
    Food("Milk (semi-skimmed)", 46.0, 3.4, 4.8, 1.7, 250, "glass", "ml"),
    Food("Milk (whole)", 61.0, 3.2, 4.8, 3.3, 250, "glass", "ml"),
    Food("Kefir", 41.0, 3.6, 4.5, 1.0, 250, "glass", "ml"),
    Food("Cheddar cheese", 403.0, 25.0, 1.3, 33.0),
    Food("Mozzarella", 254.0, 18.0, 2.2, 20.0, 125, "ball"),
    Food("Feta cheese", 264.0, 14.0, 4.0, 21.0),
    Food("Parmesan", 431.0, 38.0, 4.1, 29.0),
    Food("Butter", 717.0, 0.9, 0.1, 81.0, 14, "tbsp"),
) + group(
    "Plant protein",
    Food("Tofu (firm)", 144.0, 17.0, 3.0, 9.0),
    Food("Tempeh", 192.0, 20.0, 7.6, 10.8),
    Food("Edamame", 121.0, 11.9, 8.9, 5.2),
    Food("Lentils (cooked)", 116.0, 9.0, 20.0, 0.4),
    Food("Chickpeas (cooked)", 164.0, 8.9, 27.0, 2.6),
    Food("Black beans (cooked)", 132.0, 8.9, 23.7, 0.5),
    Food("Kidney beans (cooked)", 127.0, 8.7, 22.8, 0.5),
    Food("Hummus", 166.0, 8.0, 14.0, 10.0),
    Food("Soy milk (unsweetened)", 33.0, 3.3, 0.7, 1.8, 250, "glass", "ml"),
) + group(
    "Grains, bread and potatoes",
    Food("White rice (cooked)", 130.0, 2.7, 28.0, 0.3),
    Food("Brown rice (cooked)", 123.0, 2.7, 26.0, 1.0),
    Food("Pasta (cooked)", 158.0, 5.8, 31.0, 0.9),
    Food("Egg noodles (cooked)", 138.0, 4.5, 25.0, 2.1),
    Food("Quinoa (cooked)", 120.0, 4.4, 21.0, 1.9),
    Food("Couscous (cooked)", 112.0, 3.8, 23.0, 0.2),
    Food("Bulgur (cooked)", 83.0, 3.1, 18.6, 0.2),
    Food("Polenta (mămăligă)", 72.0, 1.7, 15.5, 0.3),
    Food("Oats", 389.0, 17.0, 66.0, 7.0, 40, "bowl"),
    Food("Muesli (no added sugar)", 360.0, 10.0, 66.0, 6.0, 45, "bowl"),
    Food("Cornflakes", 357.0, 7.5, 84.0, 0.4, 30, "bowl"),
    Food("Granola", 471.0, 10.0, 64.0, 20.0),
    Food("Wholegrain bread", 247.0, 13.0, 41.0, 3.4, 35, "slice"),
    Food("White bread", 265.0, 9.0, 49.0, 3.2, 30, "slice"),
    Food("Bagel", 250.0, 10.0, 49.0, 1.5, 100, "bagel"),
    Food("Tortilla wrap", 312.0, 8.3, 52.0, 8.0, 60, "wrap"),
    Food("Rice cakes", 387.0, 8.0, 81.0, 3.0, 9, "cake"),
    Food("Potatoes (boiled)", 87.0, 1.9, 20.0, 0.1),
    Food("Baked potato", 93.0, 2.5, 21.0, 0.1, 200, "potato"),
    Food("Sweet potato (baked)", 90.0, 2.0, 21.0, 0.2, 150, "potato"),
) + group(
    "Fruit",
    Food("Banana", 89.0, 1.1, 23.0, 0.3, 120, "banana"),
    Food("Apple", 52.0, 0.3, 14.0, 0.2, 180, "apple"),
    Food("Orange", 47.0, 0.9, 12.0, 0.1, 150, "orange"),
    Food("Pear", 57.0, 0.4, 15.0, 0.1, 180, "pear"),
    Food("Peach", 39.0, 0.9, 10.0, 0.3, 150, "peach"),
    Food("Kiwi", 61.0, 1.1, 15.0, 0.5, 75, "kiwi"),
    Food("Strawberries", 32.0, 0.7, 7.7, 0.3),
    Food("Blueberries", 57.0, 0.7, 14.0, 0.3),
    Food("Cherries", 63.0, 1.1, 16.0, 0.2),
    Food("Grapes", 69.0, 0.7, 18.0, 0.2),
    Food("Mango", 60.0, 0.8, 15.0, 0.4),
    Food("Pineapple", 50.0, 0.5, 13.0, 0.1),
    Food("Watermelon", 30.0, 0.6, 7.6, 0.2),
    Food("Avocado", 160.0, 2.0, 9.0, 15.0, 150, "avocado"),
    Food("Dates", 277.0, 1.8, 75.0, 0.2, 24, "date"),
    Food("Raisins", 299.0, 3.1, 79.0, 0.5),
) + group(
    "Vegetables",
    Food("Broccoli", 34.0, 2.8, 7.0, 0.4),
    Food("Spinach", 23.0, 2.9, 3.6, 0.4),
    Food("Mixed salad", 17.0, 1.2, 3.0, 0.2),
    Food("Tomato", 18.0, 0.9, 3.9, 0.2, 120, "tomato"),
    Food("Cucumber", 15.0, 0.7, 3.6, 0.1),
    Food("Bell pepper", 31.0, 1.0, 6.0, 0.3, 150, "pepper"),
    Food("Carrot", 41.0, 0.9, 10.0, 0.2, 60, "carrot"),
    Food("Onion", 40.0, 1.1, 9.3, 0.1),
    Food("Mushrooms", 22.0, 3.1, 3.3, 0.3),
    Food("Green beans", 31.0, 1.8, 7.0, 0.2),
    Food("Peas (cooked)", 84.0, 5.4, 15.6, 0.2),
    Food("Sweetcorn", 86.0, 3.3, 19.0, 1.4),
    Food("Cauliflower", 25.0, 1.9, 5.0, 0.3),
    Food("Courgette", 17.0, 1.2, 3.1, 0.3),
    Food("Cabbage", 25.0, 1.3, 5.8, 0.1),
) + group(
    "Nuts, seeds and oils",
    Food("Almonds", 579.0, 21.0, 22.0, 50.0),
    Food("Walnuts", 654.0, 15.0, 14.0, 65.0),
    Food("Cashews", 553.0, 18.0, 30.0, 44.0),
    Food("Peanuts", 567.0, 26.0, 16.0, 49.0),
    Food("Sunflower seeds", 584.0, 21.0, 20.0, 51.0),
    Food("Chia seeds", 486.0, 17.0, 42.0, 31.0, 12, "tbsp"),
    Food("Peanut butter", 588.0, 25.0, 20.0, 50.0, 16, "tbsp"),
    Food("Almond butter", 614.0, 21.0, 19.0, 56.0, 16, "tbsp"),
    Food("Olive oil", 884.0, 0.0, 0.0, 100.0, 14, "tbsp"),
    Food("Mayonnaise", 680.0, 1.0, 0.6, 75.0, 15, "tbsp"),
) + group(
    "Meals and takeaway",
    Food("Spaghetti bolognese", 130.0, 7.0, 16.0, 4.0),
    Food("Lasagne", 150.0, 8.0, 13.0, 7.0),
    Food("Chicken curry", 140.0, 12.0, 6.0, 8.0),
    Food("Caesar salad with chicken", 130.0, 9.0, 5.0, 8.0),
    Food("Burger (in a bun)", 255.0, 13.0, 25.0, 11.0, 220, "burger"),
    Food("Kebab wrap", 215.0, 11.0, 20.0, 10.0, 350, "wrap"),
    Food("Fried chicken", 260.0, 24.0, 9.0, 14.0),
    Food("Sushi (maki)", 145.0, 6.0, 26.0, 2.0, 30, "piece"),
    Food("Pizza", 266.0, 11.0, 33.0, 10.0, 107, "slice"),
    Food("French fries", 312.0, 3.4, 41.0, 15.0),
) + group(
    "Romanian food",
    Food("Sarmale (cabbage rolls)", 165.0, 8.0, 9.0, 11.0, 70, "roll"),
    Food("Mici (grilled sausages)", 270.0, 16.0, 1.5, 22.0, 50, "piece"),
    Food("Ciorbă (sour soup)", 55.0, 3.5, 4.5, 2.5, 300, "bowl", "ml"),
    Food("Telemea cheese", 270.0, 17.0, 1.5, 21.0),
    Food("Cașcaval cheese", 350.0, 25.0, 1.5, 27.0),
    Food("Zacuscă (vegetable spread)", 120.0, 1.6, 9.0, 9.0),
    Food("Covrig (bread pretzel)", 300.0, 9.0, 60.0, 3.0, 80, "covrig"),
    Food("Cozonac (sweet bread)", 350.0, 8.0, 55.0, 11.0, 60, "slice"),
) + group(
    "Snacks and sweets",
    Food("Dark chocolate 70%", 598.0, 7.8, 46.0, 43.0),
    Food("Milk chocolate", 535.0, 7.7, 59.0, 30.0),
    Food("Chocolate chip cookie", 488.0, 5.5, 64.0, 24.0, 15, "cookie"),
    Food("Croissant", 406.0, 8.2, 46.0, 21.0, 60, "croissant"),
    Food("Doughnut", 421.0, 5.0, 49.0, 23.0, 60, "doughnut"),
    Food("Ice cream (vanilla)", 207.0, 3.5, 24.0, 11.0, 70, "scoop"),
    Food("Potato crisps", 536.0, 7.0, 53.0, 35.0),
    Food("Popcorn (air-popped)", 387.0, 13.0, 78.0, 4.5),
    Food("Cereal bar", 400.0, 6.0, 68.0, 12.0, 25, "bar"),
    Food("Honey", 304.0, 0.3, 82.0, 0.0, 21, "tbsp"),
    Food("Jam", 250.0, 0.4, 62.0, 0.1, 15, "tbsp"),
) + group(
    "Drinks",
    Food("Coffee (black)", 2.0, 0.3, 0.0, 0.0, 240, "cup", "ml"),
    Food("Latte (semi-skimmed)", 43.0, 3.0, 4.5, 1.6, 350, "cup", "ml"),
    Food("Orange juice", 45.0, 0.7, 10.0, 0.2, 250, "glass", "ml"),
    Food("Apple juice", 46.0, 0.1, 11.0, 0.1, 250, "glass", "ml"),
    Food("Fruit smoothie", 55.0, 0.6, 13.0, 0.2, 250, "glass", "ml"),
    Food("Protein shake (ready to drink)", 50.0, 8.5, 3.0, 0.5, 330, "bottle", "ml"),
    Food("Sports drink", 26.0, 0.0, 6.4, 0.0, 500, "bottle", "ml"),
    Food("Energy drink", 45.0, 0.0, 11.0, 0.0, 250, "can", "ml"),
    Food("Cola", 42.0, 0.0, 10.6, 0.0, 330, "can", "ml"),
    Food("Beer", 43.0, 0.5, 3.6, 0.0, 500, "pint", "ml"),
    Food("Red wine", 85.0, 0.1, 2.6, 0.0, 150, "glass", "ml"),
) + group(
    "Supplements",
    Food("Whey protein", 400.0, 80.0, 8.0, 6.0, 30, "scoop"),
    Food("Casein protein", 360.0, 80.0, 6.0, 1.5, 30, "scoop"),
    Food("Protein bar", 350.0, 30.0, 35.0, 10.0, 60, "bar"),
)

/** The food groups, in the order they're listed. */
val FOOD_GROUPS: List<String> = FOODS.map { it.cat }.distinct()

/** Foods whose name contains what's typed (accents optional: "mamaliga" finds "mămăligă"). */
fun searchFoods(q: String): List<Food> {
    val t = fold(q.trim().lowercase())
    if (t.isEmpty()) return FOODS
    return FOODS.filter { fold(it.n.lowercase()).contains(t) }
        .sortedBy { if (fold(it.n.lowercase()).startsWith(t)) 0 else 1 }
}

val MEALS = listOf("breakfast" to "Breakfast", "lunch" to "Lunch", "dinner" to "Dinner", "snack" to "Snacks")
val WORKOUT_TYPES = listOf("strength" to "Strength", "hiit" to "HIIT", "cardio" to "Cardio", "endurance" to "Endurance", "mixed" to "Mixed")
val GOALS = listOf("lose" to "Lose fat", "maintain" to "Maintain", "gain" to "Build muscle", "perf" to "Performance")
val LIFE = listOf("desk" to "Mostly sitting (desk job)", "feet" to "On my feet a lot", "active" to "Physical job")

val GOAL_WHY = mapOf(
    "lose" to "A moderate deficit so you lose fat while keeping your strength. Extra protein protects muscle.",
    "maintain" to "Matches what you burn, so your weight stays steady while you train.",
    "gain" to "A small surplus for lean muscle gain without too much fat.",
    "perf" to "A little above maintenance with plenty of carbs to fuel hard sessions.",
)

// ---- Motivational quotes ----
val QUOTES = listOf(
    "Strong is built one rep at a time.",
    "You don’t have to be extreme. Just consistent.",
    "The hardest lift of the day is getting out the door.",
    "Progress, not perfection.",
    "Your only competition is who you were yesterday.",
    "Small steps every day add up to big results.",
    "Show up, especially on the days you don’t feel like it.",
    "Motivation starts it. Habit keeps it going.",
    "Earn your rest day.",
    "The weight doesn’t get lighter. You get stronger.",
    "Make your future self proud.",
    "Consistency beats intensity.",
    "Hard sessions build quiet confidence.",
    "Don’t wish for it. Train for it.",
    "Bad days make good stories. Train anyway.",
    "Good form first. Heavy weights later.",
    "Every session is a promise you kept to yourself.",
    "The bar doesn’t care about excuses.",
    "Slow progress is still progress.",
    "Discipline is doing it when nobody is watching.",
)

val FOOD_QUOTES = listOf(
    "Fuel the body, train the mind.",
    "Eat well, lift well, sleep well. Repeat.",
    "You can’t out-train a bad diet.",
    "Abs are built in the gym and revealed in the kitchen.",
    "Food is fuel. Choose premium.",
    "Protein first, excuses never.",
)

// ---- Terms and conditions (plain-language starting point; have it checked by a lawyer before launch) ----
val TERMS = listOf(
    "About Setmate" to "Setmate is an app for sharing workouts, tracking your training and logging what you eat. By creating an account or using the app you agree to these terms.",
    "Your account" to "You need to be at least 16 to use Setmate. Keep your password private and tell us if you think someone else has used your account. You are responsible for what happens on your account.",
    "Health and safety" to "Workouts, exercise tips, calorie targets and macros in Setmate are general information, not medical advice. Calorie targets are estimates based on a standard formula. Talk to a doctor before starting a new training or diet plan, especially if you have an injury, a health condition or are pregnant. Stop any exercise that causes pain. You train at your own risk.",
    "What you post" to "You own the workouts, photos, comments and other content you add. Workouts you post, and your comments and reactions on posts, are visible to everyone using Setmate, together with your name and username. Gym check-ins and their photos are only shared with your buddies. You give Setmate permission to store and show your content in this way. Don’t post anything illegal, hateful, sexual, or that belongs to someone else, and don’t harass other people. We can remove content or close accounts that break these rules.",
    "Your data" to "We store your email, username, profile, measurements, records, check-in photos, food log and any feedback you send. Your password is stored only as a secure hash, so nobody can read it. We use your data only to run the app, and we don’t sell it. You can change your email and password in Settings, and Delete my account removes your account and all of this data for good.",
    "Setmate Pro" to "Pro features (buddies, gym calendar and challenges) are free for everyone for now. If paid plans are added, the price and billing terms will be shown before you pay. Your name and username can be found by other users so they can add you as a buddy; you only become buddies when you accept.",
    "Changes and availability" to "We may update the app and these terms. If the changes are important we’ll tell you in the app. We try to keep Setmate running, but we can’t promise it will always be available or free of errors.",
    "Contact" to "Questions about these terms? Send us a message from Settings › Support the app.",
)
const val TERMS_UPDATED = "Last updated 5 December 2026"
