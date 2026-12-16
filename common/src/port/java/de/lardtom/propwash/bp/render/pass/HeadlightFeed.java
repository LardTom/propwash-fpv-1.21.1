package de.lardtom.propwash.bp.render.pass;

public interface HeadlightFeed {
    boolean active();

    float red();

    float green();

    float blue();

    float gain();
}
