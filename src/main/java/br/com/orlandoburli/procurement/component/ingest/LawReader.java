package br.com.orlandoburli.procurement.component.ingest;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeVisitor;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.ingest.Norm;

/** A norm's page as one document: one line per paragraph, without revoked wording. */
@Component
public class LawReader {

    /** The page keeps replaced wording visible, struck through by tag or by style. */
    private static final String REVOKED = "strike, s, del, [style*=line-through]";

    public Document read(Path html, Norm norm) throws IOException {
        org.jsoup.nodes.Document page = Jsoup.parse(decode(Files.readAllBytes(html)));
        page.select(REVOKED).remove();
        return Document.builder()
            .text(lines(page.body()))
            .metadata(Map.of("source", "norm", "norm", norm.id(), "type", norm.type().name(),
                "title", norm.title()))
            .build();
    }

    /**
     * planalto.gov.br serves windows-1252 and says so only in the HTTP header, which a saved
     * file does not keep. A browser may also save the page as UTF-8, so try that first.
     */
    private static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        }
        catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }

    /** Line breaks in the HTML source mean nothing; only block elements break a line. */
    private static String lines(Element body) {
        StringBuilder text = new StringBuilder();
        body.traverse(new NodeVisitor() {
            @Override
            public void head(Node node, int depth) {
                if (node instanceof TextNode t) {
                    text.append(t.getWholeText().replaceAll("[\\s\\u00a0]+", " "));
                }
                else if (node instanceof Element e && (e.isBlock() || e.nameIs("br"))) {
                    text.append('\n');
                }
            }

            @Override
            public void tail(Node node, int depth) {
                if (node instanceof Element e && e.isBlock()) {
                    text.append('\n');
                }
            }
        });
        return text.toString().replaceAll(" *\n\\s*", "\n").strip();
    }
}
