package cz.chatapp.desktop.ui;

import javafx.application.Platform;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Brings the result of a background call back to the JavaFX thread, the only one that may touch the UI. */
final class Fx {
    private Fx() {
    }

    static <T> void then(CompletableFuture<T> call, Consumer<T> onSuccess, Consumer<Throwable> onFailure) {
        call.whenComplete((result, error) -> Platform.runLater(() -> {
            if (error == null) {
                onSuccess.accept(result);
            } else {
                onFailure.accept(error);
            }
        }));
    }
}
