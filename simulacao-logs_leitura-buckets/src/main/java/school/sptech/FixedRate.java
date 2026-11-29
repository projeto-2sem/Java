package school.sptech;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class FixedRate {

    public static void main(String[] args) {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        // scheduleAtFixedRate(): intervalo contado do início de uma execução ao início da próxima
        scheduler.scheduleAtFixedRate(
                () -> Main.main(new String[0]),
                1,
                15,
                TimeUnit.MINUTES
        );
    }
}
