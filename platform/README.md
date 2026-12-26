# Jyaguchi portable components 0.1
Java 21. Both classes are under org.jyaguchi.platform. No Jato dependency.

Deployment.detect(root) reads OS and JVM-visible architecture, CPU count, memory, JVM maximum heap, usable storage and Linux board metadata. A negative memory or disk value means unknown. AUTO suggests Raspberry Pi on a matching Linux device-tree model, Edge Gateway on two or fewer processors or below 4 GiB, Workstation on 12+ processors with 16+ GiB, Desktop otherwise. These are editable policy choices. Use Choice.load(path), effective(host), interval(host) and save(path). Use a separate writable file in each application's configuration directory. No OS changes or network access.

SwingLanguages is instance scoped. Create one per application. Call load(configDir) with fonts and languages folders as in this kit. Translate the right side of the first equals sign per line in languages/<tag>.txt. The English key names the language. Use a writable configuration directory for language.local.properties. Use the Swing event thread for widget operations.

    SwingLanguages ui = new SwingLanguages();
    ui.load(configDir);
    ui.bind(button, "Start simulation");
    ui.combo(selector);
    frame.setJMenuBar(ui.menu(root, () -> tabs.setTitleAt(0,ui.t("Settings"))));

Use ui.choose(font,text) for custom drawing. The provided dictionaries contain Jato labels as examples. Replace with your own application strings. Keep the bundled font license with redistributed fonts.

Build from the kit root or Jato repository root with python tools/python/build_platform.py. Output is build/jyaguchi-platform.jar. Place it on the Java classpath and keep configuration outside the JAR.
