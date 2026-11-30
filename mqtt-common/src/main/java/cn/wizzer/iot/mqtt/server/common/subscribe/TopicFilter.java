package cn.wizzer.iot.mqtt.server.common.subscribe;

public final class TopicFilter {
    private TopicFilter() {
    }

    public static boolean valid(String filter) {
        if (filter.isEmpty()) return false;
        String[] levels = filter.split("/", -1);
        for (int i = 0; i < levels.length; i++) {
            String level = levels[i];
            if (level.contains("#") && !(level.equals("#") && i == levels.length - 1)) return false;
            if (level.contains("+") && !level.equals("+")) return false;
        }
        return true;
    }

    public static boolean matches(String filter, String topic) {
        if (topic.startsWith("$") && (filter.startsWith("+") || filter.startsWith("#"))) return false;
        String[] filters = filter.split("/", -1);
        String[] levels = topic.split("/", -1);
        for (int i = 0; i < filters.length; i++) {
            if (filters[i].equals("#")) return i == filters.length - 1;
            if (i == levels.length || !(filters[i].equals("+") || filters[i].equals(levels[i]))) return false;
        }
        return filters.length == levels.length;
    }
}
