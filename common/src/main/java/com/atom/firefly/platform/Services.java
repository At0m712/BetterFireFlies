package com.atom.firefly.platform;

import com.atom.firefly.Constants;

import java.util.ServiceLoader;

public final class Services {

    public static final IPlatformHelper PLATFORM = load(IPlatformHelper.class);

    private Services() {}

    public static <T> T load(Class<T> clazz) {
        final T loadedService = ServiceLoader.load(clazz)
                .findFirst()
                .orElseThrow(() -> new NullPointerException(
                        "Impossible de charger le service : " + clazz.getName()
                ));
        Constants.LOG.debug("Service chargé : {} ({})", loadedService.getClass().getSimpleName(), clazz.getSimpleName());
        return loadedService;
    }
}