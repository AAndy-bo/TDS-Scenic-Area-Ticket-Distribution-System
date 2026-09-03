// 临时工具：生成 BCrypt 密文（用完即删）
// 直接用 BCrypt 静态类，避开 commons-logging 依赖
import org.springframework.security.crypto.bcrypt.BCrypt;

public class BcryptGen {
    public static void main(String[] args) {
        String[] plains = {"admin123", "op123456", "ch123456", "123456"};
        for (String p : plains) {
            String hash = BCrypt.hashpw(p, BCrypt.gensalt(10));
            boolean ok = BCrypt.checkpw(p, hash);
            System.out.println(p + " => " + hash + "  (match=" + ok + ")");
        }
    }
}
