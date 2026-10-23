package com.example.appproyecto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RecipeCatalog {

    public static List<RecipeModel> getRecipes() {
        List<RecipeModel> list = new ArrayList<>();

        // 1. Tortilla de verduras
        list.add(new RecipeModel(
                "receta_1",
                "Tortilla de verduras",
                20,
                "Fácil",
                2,
                R.drawable.tortilla_verduras,
                true,
                Arrays.asList(
                        new RecipeModel.RecipeIngredient("Huevos", "3 uds"),
                        new RecipeModel.RecipeIngredient("Cebolla", "1 ud"),
                        new RecipeModel.RecipeIngredient("Pimiento", "1 ud"),
                        new RecipeModel.RecipeIngredient("Ajo", "2 dientes"),
                        new RecipeModel.RecipeIngredient("Aceite de oliva", "2 cdas"),
                        new RecipeModel.RecipeIngredient("Tomate", "1 ud")
                ),
                Arrays.asList(
                        "Picar la cebolla, el pimiento, el tomate y los ajos finamente.",
                        "Sofreír las verduras en una sartén con aceite de oliva a fuego medio durante 10 minutos.",
                        "Batir los huevos en un bol grande con una pizca de sal.",
                        "Mezclar las verduras sofritas con los huevos batidos.",
                        "Cuajar la tortilla en la sartén durante 3-4 minutos por cada lado.",
                        "Servir caliente."
                ),
                false,
                "vegetable omelette cheese tomato",
                "Spanish omelette",
                "omelette"
        ));

        // 2. Pollo con arroz
        list.add(new RecipeModel(
                "receta_2",
                "Pollo con arroz",
                45,
                "Media",
                4,
                R.drawable.pollo_con_arroz,
                false,
                Arrays.asList(
                        new RecipeModel.RecipeIngredient("Pollo", "500 g"),
                        new RecipeModel.RecipeIngredient("Arroz", "200 g"),
                        new RecipeModel.RecipeIngredient("Cebolla", "1 ud"),
                        new RecipeModel.RecipeIngredient("Ajo", "2 dientes"),
                        new RecipeModel.RecipeIngredient("Pimiento", "1 ud"),
                        new RecipeModel.RecipeIngredient("Tomate", "1 ud"),
                        new RecipeModel.RecipeIngredient("Aceite de oliva", "2 cdas")
                ),
                Arrays.asList(
                        "Cortar el pollo en trozos y dorarlo en una cazuela con aceite de oliva.",
                        "Picar la cebolla, ajo, pimiento y tomate para hacer un sofrito aromático.",
                        "Agregar el arroz y sofreír durante 2 minutos junto al pollo.",
                        "Añadir agua o caldo (el doble que de arroz) y cocinar 20 minutos a fuego medio.",
                        "Dejar reposar 5 minutos antes de servir."
                ),
                false,
                "chicken and rice dish",
                "chicken rice cooked",
                "chicken rice"
        ));

        // 3. Pasta cremosa con queso
        list.add(new RecipeModel(
                "receta_3",
                "Pasta cremosa",
                30,
                "Fácil",
                2,
                R.drawable.pasta_cremosa,
                true,
                Arrays.asList(
                        new RecipeModel.RecipeIngredient("Pasta", "250 g"),
                        new RecipeModel.RecipeIngredient("Queso", "150 g"),
                        new RecipeModel.RecipeIngredient("Leche", "100 ml"),
                        new RecipeModel.RecipeIngredient("Ajo", "1 diente"),
                        new RecipeModel.RecipeIngredient("Aceite de oliva", "1 cda")
                ),
                Arrays.asList(
                        "Cocer la pasta en agua hirviendo con sal según las instrucciones del paquete.",
                        "En una sartén, dorar el ajo picado con un hilo de aceite de oliva.",
                        "Añadir la leche y el queso rallado a fuego lento hasta fundir por completo.",
                        "Mezclar la pasta escurrida con la salsa cremosa de queso.",
                        "Servir bien caliente con pimienta recién molida."
                ),
                false,
                "creamy cheese pasta",
                "pasta with cheese sauce",
                "pasta"
        ));

        // 4. Ensalada de pollo
        list.add(new RecipeModel(
                "receta_4",
                "Ensalada de pollo",
                15,
                "Fácil",
                2,
                R.drawable.ensalada_pollo,
                false,
                Arrays.asList(
                        new RecipeModel.RecipeIngredient("Pollo", "250 g"),
                        new RecipeModel.RecipeIngredient("Tomate", "2 uds"),
                        new RecipeModel.RecipeIngredient("Lechuga", "1 ud"),
                        new RecipeModel.RecipeIngredient("Cebolla", "0.5 ud"),
                        new RecipeModel.RecipeIngredient("Aceite de oliva", "2 cdas"),
                        new RecipeModel.RecipeIngredient("Limón", "1 ud")
                ),
                Arrays.asList(
                        "Cocinar las pechugas de pollo a la plancha y cortarlas en tiras.",
                        "Lavar y cortar la lechuga, los tomates y la cebolla.",
                        "Colocar los vegetales en una ensaladera e incorporar las tiras de pollo.",
                        "Aliñar con aceite de oliva, jugo de limón y una pizca de sal."
                ),
                false,
                "chicken salad tomato lettuce",
                "chicken salad",
                "chicken"
        ));

        // 5. Sopa de verduras
        list.add(new RecipeModel(
                "receta_5",
                "Sopa de verduras",
                25,
                "Fácil",
                4,
                R.drawable.sopa_verduras,
                true,
                Arrays.asList(
                        new RecipeModel.RecipeIngredient("Zanahoria", "2 uds"),
                        new RecipeModel.RecipeIngredient("Cebolla", "1 ud"),
                        new RecipeModel.RecipeIngredient("Tomate", "2 uds"),
                        new RecipeModel.RecipeIngredient("Ajo", "2 dientes"),
                        new RecipeModel.RecipeIngredient("Pimiento", "1 ud"),
                        new RecipeModel.RecipeIngredient("Aceite de oliva", "1 cda")
                ),
                Arrays.asList(
                        "Cortar todas las verduras en cubos pequeños.",
                        "Sofreír la cebolla y el ajo en una olla con aceite de oliva.",
                        "Agregar el resto de verduras y cubrir con 1 litro de agua caliente.",
                        "Cocinar a fuego medio durante 20 minutos hasta que ablanden.",
                        "Sazonar al gusto y servir caliente."
                ),
                false,
                "vegetable soup bowl",
                "hot vegetable soup",
                "vegetable soup"
        ));

        // 6. Omelette de queso y tomate
        list.add(new RecipeModel(
                "receta_6",
                "Omelette de queso y tomate",
                10,
                "Fácil",
                1,
                R.drawable.omelette_queso_tomate,
                true,
                Arrays.asList(
                        new RecipeModel.RecipeIngredient("Huevos", "2 uds"),
                        new RecipeModel.RecipeIngredient("Queso", "50 g"),
                        new RecipeModel.RecipeIngredient("Tomate", "1 ud"),
                        new RecipeModel.RecipeIngredient("Aceite de oliva", "1 cda")
                ),
                Arrays.asList(
                        "Batir los huevos en un bol con una pizca de sal y pimienta.",
                        "Cortar el tomate en dados pequeños y rallar el queso.",
                        "Verter los huevos en la sartén caliente con aceite de oliva.",
                        "Agregar el queso y el tomate en el centro y doblar el omelette.",
                        "Servir inmediatamente."
                ),
                false,
                "cheese and tomato omelette",
                "omelette tomato",
                "omelette"
        ));

        // 7. Ternera salteada con verduras
        list.add(new RecipeModel(
                "receta_7",
                "Ternera con verduras",
                20,
                "Media",
                2,
                R.drawable.ternera_verduras,
                false,
                Arrays.asList(
                        new RecipeModel.RecipeIngredient("Carne", "300 g"),
                        new RecipeModel.RecipeIngredient("Pimiento", "1 ud"),
                        new RecipeModel.RecipeIngredient("Cebolla", "1 ud"),
                        new RecipeModel.RecipeIngredient("Ajo", "2 dientes"),
                        new RecipeModel.RecipeIngredient("Aceite de oliva", "2 cdas")
                ),
                Arrays.asList(
                        "Cortar la carne de ternera en tiras finas.",
                        "Cortar la cebolla y el pimiento en tiras longitudinales.",
                        "Saltear la carne a fuego alto en una sartén con aceite durante 3 minutos.",
                        "Añadir las verduras y saltear otros 5 minutos manteniendo las verduras crujientes.",
                        "Servir caliente."
                ),
                false,
                "beef stir fry vegetables",
                "beef pepper onion",
                "beef"
        ));

        // 8. Arroz salteado con huevo
        list.add(new RecipeModel(
                "receta_8",
                "Arroz salteado con huevo",
                15,
                "Fácil",
                2,
                R.drawable.arroz_huevo,
                true,
                Arrays.asList(
                        new RecipeModel.RecipeIngredient("Arroz", "200 g"),
                        new RecipeModel.RecipeIngredient("Huevos", "2 uds"),
                        new RecipeModel.RecipeIngredient("Zanahoria", "1 ud"),
                        new RecipeModel.RecipeIngredient("Cebolla", "0.5 ud"),
                        new RecipeModel.RecipeIngredient("Ajo", "1 diente"),
                        new RecipeModel.RecipeIngredient("Aceite de oliva", "2 cdas")
                ),
                Arrays.asList(
                        "Utilizar arroz previamente cocido.",
                        "Saltear en la sartén el ajo, la cebolla y la zanahoria bien picados.",
                        "Hacer un espacio en la sartén, verter los huevos batidos y revolver.",
                        "Incorporar el arroz y saltear todo junto a fuego vivo durante 3 minutos.",
                        "Servir inmediatamente."
                ),
                false,
                "fried rice with egg",
                "egg fried rice",
                "fried rice"
        ));

        return list;
    }

    public static RecipeModel getRecipeById(String id) {
        if (id == null) return null;
        for (RecipeModel recipe : getRecipes()) {
            if (recipe.id.equals(id)) {
                return recipe;
            }
        }
        return null;
    }
}
