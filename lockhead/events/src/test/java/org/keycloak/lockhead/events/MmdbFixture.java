package org.keycloak.lockhead.events;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes a tiny IPv4 MaxMind DB file in the GeoIP2 City layout, so tests need no downloaded database.
 * Format: https://maxmind.github.io/MaxMind-DB/ (24-bit records, data section, metadata).
 */
final class MmdbFixture {

    private record Network(String address, int prefix, String country, String city) {
    }

    private final List<Network> networks = new ArrayList<>();

    MmdbFixture add(String address, int prefix, String country, String city) {
        networks.add(new Network(address, prefix, country, city));
        return this;
    }

    Path write(Path file) throws IOException {
        // Data section: one record per network.
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        for (Network n : networks) {
            offsets.add(data.size());
            Map<String, Object> record = new LinkedHashMap<>();
            record.put("country", Map.of("iso_code", n.country(), "names", Map.of("en", n.country())));
            record.put("city", Map.of("names", Map.of("en", n.city())));
            encode(data, record);
        }

        // Search tree over 32 bits; -1 = empty, -2 - i = data of network i.
        List<int[]> nodes = new ArrayList<>();
        nodes.add(new int[] { -1, -1 });
        for (int i = 0; i < networks.size(); i++) {
            Network n = networks.get(i);
            byte[] ip = InetAddress.getByName(n.address()).getAddress();
            int node = 0;
            for (int bit = 0; bit < n.prefix(); bit++) {
                int b = (ip[bit / 8] >> (7 - bit % 8)) & 1;
                if (bit == n.prefix() - 1) {
                    nodes.get(node)[b] = -2 - i;
                } else {
                    if (nodes.get(node)[b] < 0) {
                        nodes.add(new int[] { -1, -1 });
                        nodes.get(node)[b] = nodes.size() - 1;
                    }
                    node = nodes.get(node)[b];
                }
            }
        }
        int nodeCount = nodes.size();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int[] node : nodes) {
            for (int record : node) {
                int value;
                if (record == -1) {
                    value = nodeCount;
                } else if (record <= -2) {
                    value = nodeCount + 16 + offsets.get(-2 - record);
                } else {
                    value = record;
                }
                out.write((value >> 16) & 0xff);
                out.write((value >> 8) & 0xff);
                out.write(value & 0xff);
            }
        }
        out.write(new byte[16]);
        data.writeTo(out);

        out.write(new byte[] { (byte) 0xAB, (byte) 0xCD, (byte) 0xEF });
        out.write("MaxMind.com".getBytes(StandardCharsets.US_ASCII));
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("binary_format_major_version", new UInt16(2));
        metadata.put("binary_format_minor_version", new UInt16(0));
        metadata.put("build_epoch", new UInt64(1700000000L));
        metadata.put("database_type", "GeoIP2-City");
        metadata.put("description", Map.of("en", "Lockhead test fixture"));
        metadata.put("ip_version", new UInt16(4));
        metadata.put("languages", List.of("en"));
        metadata.put("node_count", new UInt32(nodeCount));
        metadata.put("record_size", new UInt16(24));
        encode(out, metadata);

        Files.write(file, out.toByteArray());
        return file;
    }

    private record UInt16(int value) {
    }

    private record UInt32(long value) {
    }

    private record UInt64(long value) {
    }

    private static void encode(ByteArrayOutputStream out, Object value) {
        if (value instanceof String s) {
            byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
            control(out, 2, bytes.length);
            out.writeBytes(bytes);
        } else if (value instanceof Map<?, ?> map) {
            control(out, 7, map.size());
            map.forEach((k, v) -> {
                encode(out, k);
                encode(out, v);
            });
        } else if (value instanceof List<?> list) {
            control(out, 11, list.size());
            list.forEach(v -> encode(out, v));
        } else if (value instanceof UInt16 u) {
            unsigned(out, 5, u.value());
        } else if (value instanceof UInt32 u) {
            unsigned(out, 6, u.value());
        } else if (value instanceof UInt64 u) {
            unsigned(out, 9, u.value());
        } else {
            throw new IllegalArgumentException(String.valueOf(value));
        }
    }

    private static void unsigned(ByteArrayOutputStream out, int type, long value) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        boolean started = false;
        for (int shift = 56; shift >= 0; shift -= 8) {
            int b = (int) ((value >> shift) & 0xff);
            if (b != 0 || started) {
                bytes.write(b);
                started = true;
            }
        }
        control(out, type, bytes.size());
        out.writeBytes(bytes.toByteArray());
    }

    private static void control(ByteArrayOutputStream out, int type, int size) {
        if (size >= 29) {
            throw new IllegalArgumentException("fixture values must be short");
        }
        if (type <= 7) {
            out.write((type << 5) | size);
        } else {
            out.write(size);
            out.write(type - 7);
        }
    }
}
