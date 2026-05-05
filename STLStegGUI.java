package roj;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.security.SecureRandom;
import java.util.*;
import java.util.List;

public class STLStegGUI {
    private static JFrame frame;
    private static JTextArea logArea;
    private static JTextField inputField;
    private static File sourceFile;
    private static File compareFile;
    
    // Define the header static variable, as in the original code
    private static byte[] header = new byte[80];

    // Define the Face class (copied from original code)
    static final class Face {
        final byte[] triangle = new byte[12 * 4];
        byte[] extraData;

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;

            Face info = (Face) o;
            return Arrays.equals(triangle, info.triangle);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(triangle);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            createGUI();
        });
    }

    private static void createGUI() {
        frame = new JFrame("STL Steganography");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(600, 400);
        frame.setLayout(new BorderLayout());

        // Log area
        logArea = new JTextArea();
        logArea.setEditable(false);
        JScrollPane scrollPane = new JScrollPane(logArea);
        frame.add(scrollPane, BorderLayout.CENTER);

        // Input Panel
        JPanel inputPanel = new JPanel();
        inputPanel.setLayout(new BorderLayout());
        inputField = new JTextField();
        inputPanel.add(inputField, BorderLayout.CENTER);

        // Buttons
        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new FlowLayout());

        JButton addButton = new JButton("Add Info");
        addButton.addActionListener(e -> addInfo());
        buttonPanel.add(addButton);

        JButton getButton = new JButton("Get Info");
        getButton.addActionListener(e -> getInfo());
        buttonPanel.add(getButton);

        JButton browseSourceButton = new JButton("Browse Source File");
        browseSourceButton.addActionListener(e -> chooseSourceFile());
        buttonPanel.add(browseSourceButton);

        JButton browseCompareButton = new JButton("Browse Compare File");
        browseCompareButton.addActionListener(e -> chooseCompareFile());
        buttonPanel.add(browseCompareButton);

        frame.add(inputPanel, BorderLayout.NORTH);
        frame.add(buttonPanel, BorderLayout.SOUTH);

        frame.setVisible(true);
    }

    private static void logMessage(String message) {
        logArea.append(message + "\n");
    }

    private static void chooseSourceFile() {
        JFileChooser fileChooser = new JFileChooser();
        int returnValue = fileChooser.showOpenDialog(frame);
        if (returnValue == JFileChooser.APPROVE_OPTION) {
            sourceFile = fileChooser.getSelectedFile();
            logMessage("Source file selected: " + sourceFile.getAbsolutePath());
        }
    }

    private static void chooseCompareFile() {
        JFileChooser fileChooser = new JFileChooser();
        int returnValue = fileChooser.showOpenDialog(frame);
        if (returnValue == JFileChooser.APPROVE_OPTION) {
            compareFile = fileChooser.getSelectedFile();
            logMessage("Compare file selected: " + compareFile.getAbsolutePath());
        }
    }

    private static void addInfo() {
        if (sourceFile == null) {
            logMessage("Please select a source file first.");
            return;
        }

        String data = inputField.getText();
        if (data.isEmpty()) {
            logMessage("Please enter data to hide.");
            return;
        }

        try {
            Face[] faces = readSource(sourceFile);
            if (faces == null) return;

            logMessage("File loaded, found " + faces.length + " vertices.");
            logMessage("Encrypting data...");

            // Prepare data to be hidden
            byte[] bytes = data.startsWith("!") ? hex2bytes(data.substring(1)) : data.getBytes("GB18030");
            Face[] encodedFaces = new Face[faces.length];
            encode1(faces, encodedFaces, bytes);

            // Save the encoded file
            JFileChooser saveFileChooser = new JFileChooser();
            int returnValue = saveFileChooser.showSaveDialog(frame);
            if (returnValue == JFileChooser.APPROVE_OPTION) {
                File toFile = saveFileChooser.getSelectedFile();
                try (DataOutputStream out = new DataOutputStream(new FileOutputStream(toFile))) {
                    out.write(header);
                    out.writeInt(Integer.reverseBytes(encodedFaces.length));
                    for (Face info : encodedFaces) {
                        out.write(info.triangle);
                        if (info.extraData != null) {
                            out.writeShort(Short.reverseBytes((short) info.extraData.length));
                            out.write(info.extraData);
                        } else {
                            out.writeShort(0);
                        }
                    }
                }
                logMessage("Data successfully encoded and saved to " + toFile.getAbsolutePath());
            }
        } catch (Exception e) {
            logMessage("Error: " + e.getMessage());
        }
    }

    private static void getInfo() {
        if (sourceFile == null || compareFile == null) {
            logMessage("Please select both source and compare files.");
            return;
        }

        try {
            Face[] sample = readSource(sourceFile);
            if (sample == null) return;
            Face[] compare = readSource(compareFile);

            logMessage("Files loaded, found " + sample.length + " vertices.");
            logMessage("Extracting data...");

            decode1(sample, compare);
        } catch (Exception e) {
            logMessage("Error: " + e.getMessage());
        }
    }

    private static Face[] readSource(File file) throws IOException {
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            in.readFully(header);
            var count = (long) Integer.reverseBytes(in.readInt()) & 0xFFFFFFFFL;
            if (count > Integer.MAX_VALUE - 16) {
                logMessage("This file contains too many vertices to process.");
                return null;
            }

            var faces = new Face[(int) count];
            for (int i = 0; i < count; i++) {
                var info = new Face();
                faces[i] = info;
                in.readFully(info.triangle);
                int attr = Short.reverseBytes(in.readShort()) & 0xFFFF;
                if (attr != 0) {
                    var b = new byte[attr];
                    in.readFully(b);
                    info.extraData = b;
                }
            }
            return faces;
        }
    }

    private static void encode1(Face[] sample, Face[] compare, byte[] bytes) throws Exception {
        int hiddenCount = sample.length;
        
        if (bytes.length > hiddenCount) {
            bytes = Arrays.copyOf(bytes, hiddenCount);
        }

        var srnd = new SecureRandom();

        ArrayList<Integer>[] moveSlot = new ArrayList[256];
        for (int i = 0; i < 256; i++) moveSlot[i] = new ArrayList<>();
        for (int i = 0; i < sample.length; i++) moveSlot[i & 0xFF].add(i);

        logMessage("Encoding data...");
        int outputIndex = 0;
        int encrypted = 0;
        for (; encrypted < bytes.length; encrypted++) {
            var set = moveSlot[(bytes[encrypted] + outputIndex) & 0xFF];
            if (set.isEmpty()) break;

            var choice = srnd.nextInt(set.size());
            var slot = set.get(choice);
            set.remove(choice);

            compare[outputIndex++] = sample[slot];
        }

        ArrayList<Integer> sum = new ArrayList<>();
        for (int i = 0; i < 256; i++) sum.addAll(moveSlot[i]);
        shuffle(sum, srnd);

        for (int i = 0; i < sum.size(); i++) {
            compare[outputIndex++] = sample[sum.get(i)];
        }

        logMessage("Successfully encrypted " + encrypted + " bytes");
    }

    private static void decode1(Face[] sample, Face[] compare) throws Exception {
        HashMap<Face, Integer> toIntMap = new HashMap<>(sample.length);
        for (int i = 0; i < sample.length; i++) toIntMap.put(sample[i], i);

        var baos = new ByteArrayOutputStream();

        // We'll try to decode the first 1000 bytes or the file size, whichever is smaller
        int len = Math.min(1000, sample.length);
        for (int i = 0; i < len; i++) {
            Integer index = toIntMap.get(compare[i]);
            if (index == null) {
                logMessage("File has been modified, cannot extract data");
                return;
            }
            baos.write((index - i) & 0xFF);
        }

        var data = baos.toByteArray();
        logMessage("Extracted data:");
        logMessage("Hex: " + bytes2hex(data));
        logMessage("String: " + new String(data, "GB18030"));
    }

    private static <T> void shuffle(List<T> list, Random r) {
        for (int i = 0; i < list.size(); i++) {
            int an = r.nextInt(list.size());
            T a = list.set(i, list.get(an));
            list.set(an, a);
        }
    }

    private static String bytes2hex(byte[] b) {
        var tmp = new char[b.length << 1];
        int off = 0;
        int j = 0;
        int end = b.length;
        while (off < end) {
            int bb = b[off++];
            tmp[j++] = b2h(bb >>> 4);
            tmp[j++] = b2h(bb & 0xf);
        }
        return new String(tmp);
    }

    private static char b2h(int a) { 
        return (char) DIGITS[a & 0xF]; 
    }

    private static final byte[] DIGITS = {
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
        'a', 'b', 'c', 'd', 'e', 'f'
    };

    public static byte[] hex2bytes(String hex) {
        byte[] out = new byte[hex.length() / 2];
        int j = 0;

        for (int i = 0; i < hex.length(); ) {
            char c = hex.charAt(i++);
            if (c == ' ' || c == '\t') continue;
            out[j++] = ((byte) ((h2b(c) << 4) | h2b(hex.charAt(i++))));
        }
        return j == out.length ? out : Arrays.copyOf(out, j);
    }

    public static int h2b(char c) {
        if (c < 0x30 || c > 0x39) {
            if ((c > 64 && c < 71) || ((c = Character.toUpperCase(c)) > 64 && c < 71)) {
                return c - 55;
            }
            throw new IllegalArgumentException("Not a hex character '" + c + "'");
        }
        return c - 0x30;
    }

    // Add other helper methods like `b2h`, `bytes2hex`, etc.
}
