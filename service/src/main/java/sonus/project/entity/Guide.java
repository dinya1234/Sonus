package sonus.project.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "guides")
public class Guide extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, unique = true)
    private ConcertRole role;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 20000)
    private String content;

    public ConcertRole getRole() {
        return role;
    }

    public void setRole(ConcertRole role) {
        this.role = role;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
