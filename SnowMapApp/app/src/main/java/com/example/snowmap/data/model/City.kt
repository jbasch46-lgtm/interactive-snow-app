package com.example.snowmap.data.model

/** [rank] 1 shows at every zoom, 2 from about a region, 3 only close in. */
class City(val name: String, val lat: Double, val lon: Double, val rank: Int)

val CITIES = listOf(
    // Northeast and nearby Canada
    City("New York", 40.71, -74.01, 1), City("Boston", 42.36, -71.06, 1),
    City("Montpelier", 44.26, -72.58, 2), City("Albany", 42.65, -73.76, 2),
    City("Augusta", 44.31, -69.78, 2), City("Quebec", 46.81, -71.21, 2),
    City("Montreal", 45.50, -73.57, 2), City("Ottawa", 45.42, -75.70, 2),
    City("Concord", 43.21, -71.54, 2), City("Hartford", 41.76, -72.67, 2),
    City("Syracuse", 43.05, -76.15, 2), City("Buffalo", 42.89, -78.88, 2),
    City("Philadelphia", 39.95, -75.17, 2), City("Pittsburgh", 40.44, -80.00, 2),
    City("Bangor", 44.80, -68.77, 2), City("Caribou", 46.86, -68.01, 2),
    City("Toronto", 43.65, -79.38, 2), City("Scranton", 41.41, -75.66, 2),
    City("Portland", 43.66, -70.26, 3), City("Burlington", 44.48, -73.21, 3),
    City("Lake Placid", 44.28, -73.98, 3), City("Plattsburgh", 44.70, -73.45, 3),
    City("Watertown", 43.97, -75.91, 3), City("Utica", 43.10, -75.23, 3),
    City("Rochester", 43.16, -77.61, 3), City("Binghamton", 42.10, -75.91, 3),
    City("Old Forge", 43.71, -74.97, 3), City("Lake George", 43.43, -73.71, 3),
    City("Rutland", 43.61, -72.97, 3), City("St. Johnsbury", 44.42, -72.02, 3),
    City("Stowe", 44.47, -72.69, 3), City("Brattleboro", 42.85, -72.56, 3),
    City("North Conway", 44.05, -71.13, 3), City("Berlin", 44.47, -71.18, 3),
    City("Lebanon", 43.64, -72.25, 3), City("Manchester", 42.99, -71.46, 3),
    City("Springfield", 42.10, -72.59, 3), City("Pittsfield", 42.45, -73.25, 3),
    City("Worcester", 42.26, -71.80, 3), City("Providence", 41.82, -71.41, 3),
    City("New Haven", 41.31, -72.92, 3), City("Poughkeepsie", 41.70, -73.92, 3),
    City("Rangeley", 44.97, -70.64, 3), City("Millinocket", 45.66, -68.71, 3),
    City("Rumford", 44.55, -70.55, 3), City("Sherbrooke", 45.40, -71.89, 3),
    // Rest of the country
    City("Washington", 38.91, -77.04, 1), City("Atlanta", 33.75, -84.39, 1),
    City("Miami", 25.76, -80.19, 1), City("Chicago", 41.88, -87.63, 1),
    City("Minneapolis", 44.98, -93.27, 1), City("Denver", 39.74, -104.99, 1),
    City("Dallas", 32.78, -96.80, 1), City("Seattle", 47.61, -122.33, 1),
    City("San Francisco", 37.77, -122.42, 1), City("Los Angeles", 34.05, -118.24, 1),
    City("Salt Lake City", 40.76, -111.89, 1), City("Billings", 45.78, -108.50, 1),
    City("Cleveland", 41.50, -81.69, 2), City("Detroit", 42.33, -83.05, 2),
    City("Charleston", 38.35, -81.63, 2), City("Roanoke", 37.27, -79.94, 2),
    City("Richmond", 37.54, -77.44, 2), City("Charlotte", 35.23, -80.84, 2),
    City("Nashville", 36.16, -86.78, 2), City("St. Louis", 38.63, -90.20, 2),
    City("Indianapolis", 39.77, -86.16, 2), City("Milwaukee", 43.04, -87.91, 2),
    City("Marquette", 46.54, -87.40, 2), City("Duluth", 46.79, -92.10, 2),
    City("Fargo", 46.88, -96.79, 2), City("Bismarck", 46.81, -100.78, 2),
    City("Rapid City", 44.08, -103.23, 2), City("Omaha", 41.26, -95.93, 2),
    City("Kansas City", 39.10, -94.58, 2), City("Albuquerque", 35.08, -106.65, 2),
    City("Flagstaff", 35.20, -111.65, 2), City("Phoenix", 33.45, -112.07, 2),
    City("Las Vegas", 36.17, -115.14, 2), City("Reno", 39.53, -119.81, 2),
    City("Boise", 43.62, -116.20, 2), City("Missoula", 46.87, -113.99, 2),
    City("Spokane", 47.66, -117.43, 2), City("Portland", 45.52, -122.68, 2),
    City("Jackson", 43.48, -110.76, 3), City("Aspen", 39.19, -106.82, 3),
    City("Truckee", 39.33, -120.18, 3), City("Bend", 44.06, -121.32, 3)
)
