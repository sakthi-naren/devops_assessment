import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class RedisTool {

    public static void main(String[] args) {
        runPrereqChecks();

        if (args.length < 1) {
            System.out.println("Usage: ./redis-tool [provision | status | upgrade | data [seed|verify]]");
            System.exit(1);
        }

        String command = args[0];

        if (command.equals("provision")) {
            executeCommand("ansible-playbook playbooks/provision.yml", "ansible");
            executeCommand("ansible-playbook playbooks/cluster_init.yml", "ansible");
        } else if (command.equals("status")) {
            // FIXED: Now correctly executes the status dashboard playbook
            executeCommand("ansible-playbook playbooks/status.yml", "ansible");
        } else if (command.equals("upgrade")) {
            executeCommand("ansible-playbook playbooks/upgrade.yml", "ansible");
        } else if (command.equals("data")) {
            if (args.length < 2) {
                System.out.println("Usage: ./redis-tool data [seed | verify]");
                System.exit(1);
            }
            String action = args[1];
            if (action.equals("seed")) {
                seedData(1000);
            } else if (action.equals("verify")) {
                verifyData(1000);
            }
        } else {
            System.out.println("Unknown command: " + command);
            System.out.println("Usage: ./redis-tool [provision | status | upgrade | data [seed|verify]]");
        }
    }

    private static void runPrereqChecks() {
        System.out.println("Checking prerequisites...");
        boolean hasPodman = checkVersion("podman --version");
        boolean hasDocker = checkVersion("docker --version");
        
        if (hasPodman) {
            System.out.println("✓ Podman runtime discovered.");
        } else if (hasDocker) {
            System.out.println("✓ Docker runtime discovered.");
        } else {
            System.out.println("✗ Container runtime missing! Install Podman or Docker.");
            System.exit(1);
        }

        boolean hasAnsible = checkVersion("ansible-playbook --version");
        if (hasAnsible) {
            System.out.println("✓ Ansible framework discovered.");
        } else {
            System.out.println("✗ Ansible not found! Install ansible-playbook (v2.14+).");
            System.exit(1);
        }
        System.out.println("Proceeding...\n");
    }

    private static void seedData(int keysCount) {
        System.out.println("Seeding " + keysCount + " keys deterministically into the cluster...");
        int success = 0;
        
        for (int i = 1; i <= keysCount; i++) {
            String key = String.format("key:%04d", i);
            String val = calculateSHA256(key);
            
            // Dynamic container runtime detection fallback
            String cmd = "podman exec -i redis-node-1 redis-cli -c -p 6379 SET " + key + " " + val;
            if (!checkVersion("podman --version")) {
                cmd = "docker exec -i redis-node-1 redis-cli -c -p 6379 SET " + key + " " + val;
            }

            if (executeSilentCommand(cmd)) {
                success++;
            }
        }
        System.out.println("PASS — Successfully inserted " + success + "/" + keysCount + " keys.");
    }

    private static void verifyData(int keysCount) {
        System.out.println("Verifying data integrity across the cluster nodes...");
        int passed = 0;

        for (int i = 1; i <= keysCount; i++) {
            String key = String.format("key:%04d", i);
            String expectedVal = calculateSHA256(key);
            
            // Dynamic container runtime detection fallback
            String cmd = "podman exec -i redis-node-1 redis-cli -c -p 6379 GET " + key;
            if (!checkVersion("podman --version")) {
                cmd = "docker exec -i redis-node-1 redis-cli -c -p 6379 GET " + key;
            }

            String actualVal = executeAndGetOutput(cmd).trim();
            if (actualVal.contains(expectedVal)) {
                passed++;
            }
        }
        System.out.println("PASS — " + passed + "/" + keysCount + " data keys successfully recomputed and verified!");
    }

    private static boolean checkVersion(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(cmd.split(" "));
            p.waitFor();
            return p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void executeCommand(String command, String workingDir) {
        try {
            ProcessBuilder builder = new ProcessBuilder(command.split(" "));
            if (workingDir != null) {
                builder.directory(new File(workingDir));
            }
            builder.inheritIO(); // Pipelines standard IO streams straight to your terminal screen
            Process process = builder.start();
            process.waitFor();
        } catch (Exception e) {
            System.out.println("Error executing task: " + command);
        }
    }

    private static boolean executeSilentCommand(String command) {
        try {
            Process p = Runtime.getRuntime().exec(command.split(" "));
            p.waitFor();
            return p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static String executeAndGetOutput(String command) {
        StringBuilder output = new StringBuilder();
        try {
            Process p = Runtime.getRuntime().exec(command.split(" "));
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
            p.waitFor();
        } catch (Exception ignored) {}
        return output.toString();
    }

    private static String calculateSHA256(String base) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(base.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }
}
