package it.nightstack.camera;
import java.io.*;import java.util.*;
/** Independent archives with margin for ZIP framing. */
final class BenchmarkParts {
 static final long LIMIT=95_000_000L;
 static List<List<String>> group(Map<String,File> files)throws IOException{List<List<String>> groups=new ArrayList<>();List<String> current=new ArrayList<>();long bytes=0;for(Map.Entry<String,File> e:files.entrySet()){long n=e.getValue().length()+4096;if(n>LIMIT)throw new IOException("Singolo buffer troppo grande");if(bytes+n>LIMIT&&!current.isEmpty()){groups.add(current);current=new ArrayList<>();bytes=0;}current.add(e.getKey());bytes+=n;}if(!current.isEmpty())groups.add(current);return groups;}
}
