package com.cafeiq.config;

import com.cafeiq.model.*;
import com.cafeiq.repository.*;
import com.cafeiq.service.FeedbackService;
import com.cafeiq.service.KitchenService;
import com.cafeiq.service.OrderService;
import com.cafeiq.service.PaymentService;
import com.cafeiq.service.VisitService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Component
public class DataSeeder implements CommandLineRunner {
    private final UserRepository userRepo;
    private final CafeTableRepository tableRepo;
    private final MenuCategoryRepository categoryRepo;
    private final MenuItemRepository menuItemRepo;
    private final IngredientRepository ingredientRepo;
    private final RecipeItemRepository recipeRepo;
    private final PasswordEncoder passwordEncoder;
    private final VisitService visitService;
    private final OrderService orderService;
    private final KitchenService kitchenService;
    private final PaymentService paymentService;
    private final FeedbackService feedbackService;

    public DataSeeder(
            UserRepository userRepo,
            CafeTableRepository tableRepo,
            MenuCategoryRepository categoryRepo,
            MenuItemRepository menuItemRepo,
            IngredientRepository ingredientRepo,
            RecipeItemRepository recipeRepo,
            PasswordEncoder passwordEncoder,
            VisitService visitService,
            OrderService orderService,
            KitchenService kitchenService,
            PaymentService paymentService,
            FeedbackService feedbackService) {
        this.userRepo = userRepo;
        this.tableRepo = tableRepo;
        this.categoryRepo = categoryRepo;
        this.menuItemRepo = menuItemRepo;
        this.ingredientRepo = ingredientRepo;
        this.recipeRepo = recipeRepo;
        this.passwordEncoder = passwordEncoder;
        this.visitService = visitService;
        this.orderService = orderService;
        this.kitchenService = kitchenService;
        this.paymentService = paymentService;
        this.feedbackService = feedbackService;
    }

    @Override
    public void run(String... args) {
        if (userRepo.count() > 0) return;

        // 1. Seed Staff Users (password: cafeiq123 for all demo accounts)
        String hash = passwordEncoder.encode("cafeiq123");
        userRepo.saveAll(List.of(
                new User("owner", hash, "Shivraj (Owner)", Role.OWNER),
                new User("reception", hash, "Anita Desai", Role.RECEPTIONIST),
                new User("waiter1", hash, "Ravi Kumar", Role.WAITER),
                new User("waiter2", hash, "Priya Nair", Role.WAITER),
                new User("chef", hash, "Chef Vikram", Role.CHEF),
                new User("cashier", hash, "Suresh Patel", Role.CASHIER)
        ));

        // 2. Seed Cafe Tables (T1-T8)
        for (int i = 1; i <= 8; i++) {
            int cap = (i <= 4) ? 4 : (i <= 6 ? 2 : 6);
            String zone = (i <= 4) ? "Indoor" : (i <= 6 ? "Window" : "Patio");
            tableRepo.save(new CafeTable("T" + i, cap, zone));
        }

        // 3. Seed Categories
        MenuCategory coffee = categoryRepo.save(new MenuCategory("Hot & Cold Beverages", "Freshly brewed coffees, teas, and coolers", 1));
        MenuCategory snacks = categoryRepo.save(new MenuCategory("Sandwiches & Bites", "Artisan toasted sandwiches and savory snacks", 2));
        MenuCategory bowls = categoryRepo.save(new MenuCategory("Signature Bowls", "Hearty pasta, wraps, and spicy specials", 3));
        MenuCategory desserts = categoryRepo.save(new MenuCategory("Desserts", "Baked treats and sweet finishes", 4));

        // 4. Seed Ingredients
        Ingredient beans = ingredientRepo.save(new Ingredient("Espresso Beans", "grams", new BigDecimal("2000"), new BigDecimal("300"), new BigDecimal("1.50")));
        Ingredient milk = ingredientRepo.save(new Ingredient("Whole Milk", "ml", new BigDecimal("10000"), new BigDecimal("1500"), new BigDecimal("0.08")));
        Ingredient bread = ingredientRepo.save(new Ingredient("Artisan Bread", "slices", new BigDecimal("120"), new BigDecimal("20"), new BigDecimal("5.00")));
        Ingredient cheese = ingredientRepo.save(new Ingredient("Cheddar Cheese", "grams", new BigDecimal("1500"), new BigDecimal("250"), new BigDecimal("0.60")));
        Ingredient tomato = ingredientRepo.save(new Ingredient("Fresh Tomato", "grams", new BigDecimal("2000"), new BigDecimal("300"), new BigDecimal("0.10")));
        Ingredient butter = ingredientRepo.save(new Ingredient("Herb Butter", "grams", new BigDecimal("800"), new BigDecimal("120"), new BigDecimal("0.50")));
        Ingredient paneer = ingredientRepo.save(new Ingredient("Paneer Cubes", "grams", new BigDecimal("1200"), new BigDecimal("200"), new BigDecimal("0.45")));
        Ingredient spice = ingredientRepo.save(new Ingredient("Peri-Peri Spice", "grams", new BigDecimal("400"), new BigDecimal("80"), new BigDecimal("0.80")));
        Ingredient pasta = ingredientRepo.save(new Ingredient("Penne Pasta", "grams", new BigDecimal("2500"), new BigDecimal("400"), new BigDecimal("0.20")));
        Ingredient cocoa = ingredientRepo.save(new Ingredient("Dark Cocoa", "grams", new BigDecimal("600"), new BigDecimal("100"), new BigDecimal("0.90")));
        Ingredient mint = ingredientRepo.save(new Ingredient("Mint & Lime Syrup", "ml", new BigDecimal("150"), new BigDecimal("200"), new BigDecimal("0.25"))); // Intentionally low stock for alert demo!

        // 5. Seed Menu Items
        MenuItem m1 = createMenu(coffee, "Cappuccino", "Double espresso with velvety steamed milk foam", "140.00", "Veg", "Dairy", 6, 0, "https://images.unsplash.com/photo-1572442388796-11668a67e53d?w=400");
        MenuItem m2 = createMenu(coffee, "Iced Cold Coffee", "Chilled creamy espresso blend with vanilla notes", "130.00", "Veg,Cold", "Dairy", 5, 0, "https://images.unsplash.com/photo-1461023058943-07fcbe16d735?w=400");
        MenuItem m3 = createMenu(coffee, "Mint Lime Cooler", "Refreshing sparkling mint mojito (zero-proof)", "110.00", "Vegan,Cold", "None", 4, 0, "https://images.unsplash.com/photo-1513558161293-cdaf765ed2fd?w=400");
        MenuItem m4 = createMenu(snacks, "Cheese Sandwich", "Grilled artisan sourdough with cheddar, tomato & herb butter", "160.00", "Veg", "Gluten,Dairy", 8, 1, "https://images.unsplash.com/photo-1528735602780-2552fd46c7af?w=400");
        MenuItem m5 = createMenu(snacks, "Spicy Peri-Peri Paneer Sandwich", "Fiery peri-peri tossed paneer with melted cheese", "180.00", "Veg,Spicy", "Gluten,Dairy", 10, 3, "https://images.unsplash.com/photo-1553909489-cd47e0907980?w=400");
        MenuItem m6 = createMenu(snacks, "Loaded Masala Fries", "Crispy fries tossed with house peri-peri spice", "120.00", "Vegan,Spicy", "None", 7, 2, "https://images.unsplash.com/photo-1576107232684-1279f390859f?w=400");
        MenuItem m7 = createMenu(bowls, "Arrabbiata Penne Pasta", "Slow-simmered spicy tomato garlic penne", "240.00", "Veg,Spicy", "Gluten", 14, 2, "https://images.unsplash.com/photo-1621996346565-e3dbc646d9a9?w=400");
        MenuItem m8 = createMenu(bowls, "Creamy Alfredo Pasta", "Silky parmesan cream sauce with herbs", "250.00", "Veg", "Gluten,Dairy", 14, 0, "https://images.unsplash.com/photo-1555949258-eb67b1ef0ceb?w=400");
        MenuItem m9 = createMenu(desserts, "Fudge Chocolate Brownie", "Warm dark cocoa brownie served gooey", "150.00", "Veg", "Gluten,Dairy", 5, 0, "https://images.unsplash.com/photo-1564355808539-22fda35bed7e?w=400");
        MenuItem m10 = createMenu(coffee, "Bottled Mineral Water", "Chilled 750ml mineral water", "40.00", "Vegan,Cold", "None", 1, 0, "https://images.unsplash.com/photo-1560023907-5f339617ea30?w=400");

        // 6. Seed Recipes
        recipeRepo.saveAll(List.of(
                new RecipeItem(m1, beans, new BigDecimal("18")),
                new RecipeItem(m1, milk, new BigDecimal("180")),
                new RecipeItem(m2, beans, new BigDecimal("16")),
                new RecipeItem(m2, milk, new BigDecimal("220")),
                new RecipeItem(m3, mint, new BigDecimal("30")),
                new RecipeItem(m4, bread, new BigDecimal("2")),
                new RecipeItem(m4, cheese, new BigDecimal("20")),
                new RecipeItem(m4, tomato, new BigDecimal("30")),
                new RecipeItem(m4, butter, new BigDecimal("10")),
                new RecipeItem(m5, bread, new BigDecimal("2")),
                new RecipeItem(m5, paneer, new BigDecimal("70")),
                new RecipeItem(m5, cheese, new BigDecimal("20")),
                new RecipeItem(m5, spice, new BigDecimal("8")),
                new RecipeItem(m6, spice, new BigDecimal("6")),
                new RecipeItem(m7, pasta, new BigDecimal("120")),
                new RecipeItem(m7, tomato, new BigDecimal("80")),
                new RecipeItem(m7, spice, new BigDecimal("6")),
                new RecipeItem(m8, pasta, new BigDecimal("120")),
                new RecipeItem(m8, milk, new BigDecimal("150")),
                new RecipeItem(m8, cheese, new BigDecimal("35")),
                new RecipeItem(m9, cocoa, new BigDecimal("40")),
                new RecipeItem(m9, butter, new BigDecimal("20"))
        ));

        // 7. Seed 1 historical completed visit so owner dashboard has live analytics immediately
        Map<String, Object> demo = visitService.checkIn("Meera Sharma", "+91-9000011111", 3, JourneyType.SELF_SERVICE, null, "Window seat preferred");
        Visit v = (Visit) demo.get("visit");
        Order o = orderService.placeOrder(v.getId(), OrderSource.CUSTOMER_SELF_SERVICE,
                List.of(new OrderService.OrderItemInput(m4.getId(), 2, "Extra crispy"),
                        new OrderService.OrderItemInput(m1.getId(), 2, null)),
                "seed-order-1", null, null);
        var ticket = kitchenService.getQueue().get(0);
        kitchenService.updateStatus(ticket.getId(), OrderStatus.PREPARING, null, false);
        kitchenService.updateStatus(ticket.getId(), OrderStatus.READY, null, false);
        kitchenService.updateStatus(ticket.getId(), OrderStatus.SERVED, null, false);
        var pay = paymentService.initiatePayment(v.getId(), PaymentMethod.ONLINE_UPI, "seed-pay-1", "Seed demo payment");
        paymentService.verifyPayment(pay.getId(), null, null);
        paymentService.checkoutVisit(v.getId());
        feedbackService.submit(v.getId(), 5, "Amazing cheese sandwiches and super fast service!", FeedbackSource.CUSTOMER_APP, null);
    }

    private MenuItem createMenu(MenuCategory cat, String name, String desc, String price,
                                String tags, String allergens, int prep, int spicy, String imageUrl) {
        MenuItem mi = new MenuItem();
        mi.setCategory(cat);
        mi.setName(name);
        mi.setDescription(desc);
        mi.setPrice(new BigDecimal(price));
        mi.setDietaryTags(tags);
        mi.setAllergens(allergens);
        mi.setPrepTimeMinutes(prep);
        mi.setSpicyLevel(spicy);
        mi.setImageUrl(imageUrl);
        mi.setActive(true);
        return menuItemRepo.save(mi);
    }
}
