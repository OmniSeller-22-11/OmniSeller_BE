package omniseller.omniseller_be.ai.support;

import omniseller.omniseller_be.ai.dto.gateway.AiStreamListener;

import java.util.function.Consumer;

public class HeadlineStreamExtractor implements Consumer<String> {

    private static final String KEY = "\"headline\"";
    private static final int UNICODE_ESCAPE_LENGTH = 6;
    private static final int HEX_RADIX = 16;

    private final AiStreamListener listener;
    private final StringBuilder buffer = new StringBuilder();
    private int cursor = -1;
    private boolean done;

    public HeadlineStreamExtractor(AiStreamListener listener) {
        this.listener = listener;
    }

    @Override
    public void accept(String delta) {
        if (done || delta == null || delta.isEmpty()) {
            return;
        }
        buffer.append(delta);
        if (cursor < 0) {
            cursor = locateValueStart();
            if (cursor < 0) {
                return;
            }
        }
        StringBuilder decoded = new StringBuilder();
        while (cursor < buffer.length() && !done) {
            char current = buffer.charAt(cursor);
            if (current == '"') {
                done = true;
            } else if (current == '\\') {
                if (!decodeEscape(decoded)) {
                    break;
                }
            } else {
                decoded.append(current);
                cursor++;
            }
        }
        if (!decoded.isEmpty()) {
            listener.onHeadline(decoded.toString());
        }
    }

    private boolean decodeEscape(StringBuilder decoded) {
        if (cursor + 1 >= buffer.length()) {
            return false;
        }
        char escaped = buffer.charAt(cursor + 1);
        if (escaped == 'u') {
            if (cursor + UNICODE_ESCAPE_LENGTH > buffer.length()) {
                return false;
            }
            try {
                decoded.append((char) Integer.parseInt(buffer.substring(cursor + 2, cursor + UNICODE_ESCAPE_LENGTH),
                    HEX_RADIX));
            } catch (NumberFormatException e) {
                done = true;
                return false;
            }
            cursor += UNICODE_ESCAPE_LENGTH;
            return true;
        }
        decoded.append(switch (escaped) {
            case 'n' -> '\n';
            case 't' -> '\t';
            case 'r' -> '\r';
            case 'b' -> '\b';
            case 'f' -> '\f';
            default -> escaped;
        });
        cursor += 2;
        return true;
    }

    private int locateValueStart() {
        int key = buffer.indexOf(KEY);
        if (key < 0) {
            return -1;
        }
        int index = skipWhitespace(key + KEY.length());
        if (index >= buffer.length()) {
            return -1;
        }
        if (buffer.charAt(index) != ':') {
            done = true;
            return -1;
        }
        index = skipWhitespace(index + 1);
        if (index >= buffer.length()) {
            return -1;
        }
        if (buffer.charAt(index) != '"') {
            done = true;
            return -1;
        }
        return index + 1;
    }

    private int skipWhitespace(int from) {
        int index = from;
        while (index < buffer.length() && Character.isWhitespace(buffer.charAt(index))) {
            index++;
        }
        return index;
    }
}
