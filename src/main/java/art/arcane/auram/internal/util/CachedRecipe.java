package art.arcane.auram.internal.util;

import java.util.Objects;

public class CachedRecipe {
    public String drop;
    public int count;
    
    public CachedRecipe(String drop, int count) {
        this.drop = drop;
        this.count = count;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CachedRecipe recipe && count == recipe.count && Objects.equals(drop, recipe.drop);
    }

    @Override
    public int hashCode() {
        return Objects.hash(drop, count);
    }
}
