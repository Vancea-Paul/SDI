import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicInteger;


abstract class MessageProcessor {
    private final int receivePort;
    private final int sendPort;
    private final String processName;
    private final AtomicInteger messageCounter = new AtomicInteger(1); 
    private ServerSocket serverSocket;
    
    private final boolean isInitializer; 
    private static final int MAX_CYCLES = 5; 
    
    protected static final int P1_SEND_PORT = 8002;
    protected static final int P1_RECV_PORT = 8003;
    protected static final int P2_SEND_PORT = 8003;
    protected static final int P2_RECV_PORT = 8001;
    protected static final int P3_SEND_PORT = 8001;
    protected static final int P3_RECV_PORT = 8002;

    public MessageProcessor(String name, int receivePort, int sendPort, boolean isInit) {
        this.processName = name;
        this.receivePort = receivePort;
        this.sendPort = sendPort;
        this.isInitializer = isInit;
    }

    public void start() {
        try {
            serverSocket = new ServerSocket(receivePort);
            System.out.println(processName + " - Server pornit pe portul: " + receivePort);

            new Thread(this::listenForMessages).start();

            if (isInitializer) {
                Thread.sleep(1500); 
                String initialMessage = createMessage(0);
                sendMessage(initialMessage);
            }
        } catch (IOException | InterruptedException e) {
            System.err.println(processName + " - Eroare la pornire: " + e.getMessage());
        }
    }
    
    private String createMessage(int receivedId) {
        int newId = receivedId + 1;
        messageCounter.set(newId);
        return "TOKEN " + newId + " DE LA " + processName;
    }

    private void listenForMessages() {
        try {
            while (true) {
                try (Socket clientSocket = serverSocket.accept(); 
                     BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()))) {
                    
                    String receivedMessage = in.readLine();
                    if (receivedMessage != null) {
                        String[] parts = receivedMessage.split(" ");
                        int receivedId = Integer.parseInt(parts[1]);

                        System.out.println("\n[" + processName + "] Am primit: " + receivedMessage);
                        
                        String nextMessage = createMessage(receivedId);
                        sendMessage(nextMessage);
                    }
                }
            }
        } catch (IOException e) {
            System.err.println(processName + " - Eroare de comunicare (Server): " + e.getMessage());
        }
    }

    private void sendMessage(String message) {
        if (messageCounter.get() > MAX_CYCLES) { 
             System.out.println("\n[" + processName + "] S-au atins " + MAX_CYCLES + " cicluri. Opresc procesul.");
             System.exit(0); 
        }

        try (Socket socket = new Socket("localhost", sendPort); 
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {
            
            out.println(message);
            // Afiseaza destinatia (P1, P2 sau P3) bazat pe portul de trimitere
            String dest = (sendPort == P2_RECV_PORT) ? "P2" : ((sendPort == P3_RECV_PORT) ? "P3" : "P1");
            System.out.println("[" + processName + "] Trimis (" + messageCounter.get() + "): " + message + " (-> " + dest + " pe Port " + sendPort + ")");
            
        } catch (ConnectException e) {
            System.err.println("[" + processName + "] Eroare: Nu ma pot conecta la portul " + sendPort + ". Reincerc in 1s...");
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) {}
            if (isInitializer) {
                 sendMessage(createMessage(messageCounter.get() - 1));
            }
        } catch (IOException e) {
            System.err.println("[" + processName + "] Eroare de comunicare (Client): " + e.getMessage());
        }
    }
}

class P1 extends MessageProcessor {
    public P1() {
        super("P1", P1_RECV_PORT, P1_SEND_PORT, true); 
    }
}

class P2 extends MessageProcessor {
    public P2() {
        super("P2", P2_RECV_PORT, P2_SEND_PORT, false);
    }
}

class P3 extends MessageProcessor {
    public P3() {
        super("P3", P3_RECV_PORT, P3_SEND_PORT, false);
    }
}

public class RingCommunication {
    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Utilizare: java RingCommunication <P1 | P2 | P3>");
            return;
        }

        String processType = args[0].toUpperCase();
        MessageProcessor processor = null;

        switch (processType) {
            case "P1":
                processor = new P1();
                break;
            case "P2":
                processor = new P2();
                break;
            case "P3":
                processor = new P3();
                break;
            default:
                System.err.println("Argument invalid. Alegeti P1, P2 sau P3.");
                return;
        }

        if (processor != null) {
            processor.start();
        }
    }
}