package art.arcane.auram.launchbootstrap;

import art.arcane.auram.client.launch.LaunchProgress;
import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;

import java.util.List;
import java.util.Set;

public final class AuramLaunchService implements ITransformationService {
    @Override public String name() { return "auram_launch_progress"; }

    @Override public void onLoad(IEnvironment environment, Set<String> services) {}
    @Override public List<ITransformer> transformers() { return List.of(); }

    @Override
    public void initialize(IEnvironment environment) {
        String target = environment.getProperty(IEnvironment.Keys.LAUNCHTARGET.get()).orElse("");
        if (target.contains("client")) {
            environment.getProperty(IEnvironment.Keys.GAMEDIR.get()).ifPresent(game -> {
                var splash = new EarlySplash();
                LaunchProgress.startEarly(game, splash::install);
            });
        } else if (target.contains("server")) {
            environment.getProperty(IEnvironment.Keys.GAMEDIR.get())
                    .ifPresent(game -> LaunchProgress.startServer(game, true));
        }
    }
}
