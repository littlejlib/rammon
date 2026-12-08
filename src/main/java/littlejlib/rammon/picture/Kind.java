package littlejlib.rammon.picture;

public enum Kind {
    ALL("#101216"), APPS("#2f6fb3"), WINDOWS("#b0522d"), SHARED("#6b5b95"), CACHE("#3d7a5a"), FREE("#4a8f3c"), RESERVED("#5a5f66");

    public final String color;

    Kind(String color) { this.color = color; }
}
