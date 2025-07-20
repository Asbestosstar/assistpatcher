package assistpatcher;

import java.io.*;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import javassist.bytecode.ClassFile;

/**
 * Main class for generating bytecode patches between two versions of Java classes.
 * <p>
 * This class supports:
 * - Patch generation from two .jar files (all matching classes)
 * - Patch generation from two .class files
 * - Optional use of FeatureCreep Mapping Converter (via -featurecreep flag)
 * - Optional custom mapping name after -featurecreep
 */
public class AssistPatcher {

    /**
     * Main entry point for the patcher.
     * <p>
     * Usage:
     * java AssistPatcher [-featurecreep [mapping-name]] <input1> <input2> <output>
     *
     * @param args Command-line arguments:
     *             - <input1> and <input2> can be two .jar files or two .class files
     *             - <output> is a directory for JAR inputs or a file for class inputs
     *             - Optional '-featurecreep' enables the FeatureCreep Mapping Converter
     *             - Optional 'mapping-name' specifies the mapping to use (default: featurecreep-intermediary)
     */
    public static void main(String[] args) {
        if (args.length < 3) {
            System.out.println("Usage: java AssistPatcher [-featurecreep [mapping-name]] <input1> <input2> <output>");
            System.out.println("  -featurecreep   Use FeatureCreep Mapping Converter (default: hardcodes names when possible)");
            System.out.println("  mapping-name    Optional custom mapping name (default: featurecreep-intermediary)");
            System.out.println("  input1          First input file (.jar or .class)");
            System.out.println("  input2          Second input file (.jar or .class)");
            System.out.println("  output          Output directory (for JARs) or .java file (for class files)");
            return;
        }

        boolean featureCreep = false;
        String mappingName = "featurecreep-intermediary";
        int startIndex = 0;

        if (args[0].equals("-featurecreep")) {
            featureCreep = true;

            if (args.length >= 2 && !args[1].startsWith("-")) {
                mappingName = args[1];
                startIndex = 2;
                if (args.length < startIndex + 3) {
                    System.err.println("Not enough arguments after -featurecreep and mapping name.");
                    return;
                }
            } else {
                startIndex = 1;
                if (args.length < startIndex + 3) {
                    System.err.println("Not enough arguments after -featurecreep flag.");
                    return;
                }
            }
        }

        File input1 = new File(args[startIndex]);
        File input2 = new File(args[startIndex + 1]);
        File output = new File(args[startIndex + 2]);

        if (!input1.exists() || !input2.exists()) {
            System.err.println("Input files do not exist.");
            return;
        }

        if (isJarFile(input1) && isJarFile(input2)) {
            if (output.exists() && !output.isDirectory()) {
                System.err.println("Output must be a directory when inputting JAR files.");
                return;
            }

            try {
                JarFile jar1 = new JarFile(input1);
                JarFile jar2 = new JarFile(input2);

                if (!output.exists() && !output.mkdirs()) {
                    System.err.println("Failed to create output directory: " + output.getAbsolutePath());
                    return;
                }

                if (featureCreep) {
                    generatePatchsFromJarsFeatureCreepMappingConverter(jar1, jar2, output, mappingName);
                } else {
                    generatePatchsFromJars(jar1, jar2, output);
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        } else {
            if (output.isDirectory()) {
                System.err.println("Output must be a file when inputting class files.");
                return;
            }

            try (InputStream is0 = new FileInputStream(input1);
                 InputStream is1 = new FileInputStream(input2)) {

                ClassFile cf0 = new ClassFile(new DataInputStream(is0));
                ClassFile cf1 = new ClassFile(new DataInputStream(is1));

                if (featureCreep) {
                    generatePatchFeatureCreepMappingConverter(cf0, cf1, mappingName, output);
                } else {
                    generatePatch(cf0, cf1, output);
                }

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * Checks if a file is not a .class extension.
     */
    private static boolean isJarFile(File file) {
        return !file.getName().toLowerCase().endsWith(".class");
    }

    // --- Patch Generation Methods ---

    /**
     * Generates patches for all matching classes in two JAR files.
     * Uses hardcoded name mapping by default.
     */
    public static void generatePatchsFromJars(JarFile jar_0, JarFile jar_1, File output_folder) {
        try {
            Enumeration<JarEntry> entries = jar_0.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry0 = entries.nextElement();
                if (entry0.getName().endsWith(".class")) {
                    JarEntry entry1 = jar_1.getJarEntry(entry0.getName());
                    if (entry1 != null) {
                        try (InputStream is0 = jar_0.getInputStream(entry0);
                             InputStream is1 = jar_1.getInputStream(entry1)) {

                            ClassFile cf0 = new ClassFile(new DataInputStream(is0));
                            ClassFile cf1 = new ClassFile(new DataInputStream(is1));

                            File outputFile = new File(output_folder, entry0.getName());
                            outputFile.getParentFile().mkdirs();
                            generatePatch(cf0, cf1, outputFile);
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Generates patches for all matching classes in two JAR files using the FeatureCreep Mapping Converter.
     */
    public static void generatePatchsFromJarsFeatureCreepMappingConverter(JarFile jar_0, JarFile jar_1, File output_folder, String mappingName) {
        try {
            Enumeration<JarEntry> entries = jar_0.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry0 = entries.nextElement();
                if (entry0.getName().endsWith(".class")) {
                    JarEntry entry1 = jar_1.getJarEntry(entry0.getName());
                    if (entry1 != null) {
                        try (InputStream is0 = jar_0.getInputStream(entry0);
                             InputStream is1 = jar_1.getInputStream(entry1)) {

                            ClassFile cf0 = new ClassFile(new DataInputStream(is0));
                            ClassFile cf1 = new ClassFile(new DataInputStream(is1));

                            File outputFile = new File(output_folder, entry0.getName());
                            outputFile.getParentFile().mkdirs();
                            generatePatchFeatureCreepMappingConverter(cf0, cf1, mappingName, outputFile);
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Generates a patch from two class byte arrays.
     */
    public static void generatePatch(byte[] class_0, byte[] class_1, File output) {
        try {
            ClassFile cf0 = new ClassFile(new DataInputStream(new ByteArrayInputStream(class_0)));
            ClassFile cf1 = new ClassFile(new DataInputStream(new ByteArrayInputStream(class_1)));
            generatePatch(cf0, cf1, output);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Generates a patch from two class input streams.
     */
    public static void generatePatch(InputStream class_0, InputStream class_1, File output) {
        try {
            ClassFile cf0 = new ClassFile(new DataInputStream(class_0));
            ClassFile cf1 = new ClassFile(new DataInputStream(class_1));
            generatePatch(cf0, cf1, output);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Generates a patch using the FeatureCreep Mapping Converter from two class byte arrays.
     */
    public static void generatePatchFeatureCreepMappingConverter(byte[] class_0, byte[] class_1, String mapping_name, File output) {
        try {
            ClassFile cf0 = new ClassFile(new DataInputStream(new ByteArrayInputStream(class_0)));
            ClassFile cf1 = new ClassFile(new DataInputStream(new ByteArrayInputStream(class_1)));
            generatePatchFeatureCreepMappingConverter(cf0, cf1, mapping_name, output);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Generates a patch using the FeatureCreep Mapping Converter from two class input streams.
     */
    public static void generatePatchFeatureCreepMappingConverter(InputStream class_0, InputStream class_1, String mapping_name, File output) {
        try {
            ClassFile cf0 = new ClassFile(new DataInputStream(class_0));
            ClassFile cf1 = new ClassFile(new DataInputStream(class_1));
            generatePatchFeatureCreepMappingConverter(cf0, cf1, mapping_name, output);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // --- Leaf Methods (To Be Implemented Later) ---

    /**
     * Generates a patch from two ClassFile objects using hardcoded name mapping.
     */
    public static void generatePatch(ClassFile class_0, ClassFile class_1, File output) {
        // TODO: Implement actual patch generation logic using hardcoded name mapping
    }

    /**
     * Generates a patch using the FeatureCreep Mapping Converter from two ClassFile objects.
     */
    public static void generatePatchFeatureCreepMappingConverter(ClassFile class_0, ClassFile class_1, String mapping_name, File output) {
        // TODO: Implement actual patch generation logic with FeatureCreep mapping converter
    }
}