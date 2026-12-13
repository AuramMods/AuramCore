package art.arcane.auram.client.jei;

public interface JeiSearchState {
    interface Index {
        JeiSearchBinding auram$binding();
    }

    interface Filter {
        long auram$searchRevision();
    }
}
