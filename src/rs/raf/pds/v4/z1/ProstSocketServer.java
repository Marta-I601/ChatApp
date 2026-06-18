package rs.raf.pds.v4.z1;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class ProstSocketServer {

    // Mapa korisnika username -> izlazni stream
    private static Map<String, PrintWriter> clients = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            System.err.println("Usage: java ProstSocketServer <port number>");
            System.exit(1);
        }

        int portNumber = Integer.parseInt(args[0]);
        ServerSocket serverSocket = new ServerSocket(portNumber);
        System.out.println("Server osluškuje port: " + portNumber);

        // Beskonacna petlja za prihvatanje novih klijenata
        while (true) {
            Socket clientSocket = serverSocket.accept();
            new Thread(new ClientHandler(clientSocket)).start();
        }
    }

    // Klasa koja obradjuje jednog klijenta
    private static class ClientHandler implements Runnable {
        private Socket socket;
        private String username;
        private PrintWriter out;
        private BufferedReader in;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                // Prvi unos od klijenta neka bude username
                out.println("Unesi svoje korisničko ime:");
                username = in.readLine();
                clients.put(username, out);
                broadcast(">> " + username + " se priključio chatu!");

                String inputLine;
                while ((inputLine = in.readLine()) != null) {
                    if (inputLine.startsWith("/pm")) {
                        // Privatna poruka /pm korisnik tekst
                        String[] parts = inputLine.split(" ", 3);
                        if (parts.length >= 3) {
                            String targetUser = parts[1];
                            String message = parts[2];
                            sendPrivate(username, targetUser, message);
                        }
                    } else if (inputLine.startsWith("/mc")) {
                        // Multicast poruka: /mc korisnik1,korisnik2 tekst
                        String[] parts = inputLine.split(" ", 3);
                        if (parts.length >= 3) {
                            String[] targets = parts[1].split(",");
                            String message = parts[2];
                            sendMulticast(username, targets, message);
                        }
                    } else {
                        // Obicna broadcast poruka
                        broadcast(username + ": " + inputLine);
                    }
                }
            } catch (IOException e) {
                System.out.println("Greška sa klijentom: " + e.getMessage());
            } finally {
                if (username != null) {
                    clients.remove(username);
                    broadcast(">> " + username + " je napustio chat.");
                }
                try {
                    socket.close();
                } catch (IOException e) {
                }
            }
        }

        // Slanje svima
        private void broadcast(String message) {
            for (PrintWriter writer : clients.values()) {
                writer.println(message);
            }
        }

        // Privatna poruka
        private void sendPrivate(String fromUser, String toUser, String message) {
            PrintWriter targetOut = clients.get(toUser);
            if (targetOut != null) {
                targetOut.println("[Privatno od " + fromUser + "]: " + message);
                out.println("[Privatno za " + toUser + "]: " + message);
            } else {
                out.println(">> Korisnik " + toUser + " nije online.");
            }
        }

        // Multicast poruka
        private void sendMulticast(String fromUser, String[] targets, String message) {
            for (String target : targets) {
                PrintWriter targetOut = clients.get(target.trim());
                if (targetOut != null) {
                    targetOut.println("[Multicast od " + fromUser + "]: " + message);
                } else {
                    out.println(">> Korisnik " + target + " nije online.");
                }
            }
        }
    }
}
