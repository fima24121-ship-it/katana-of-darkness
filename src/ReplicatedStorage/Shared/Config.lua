local Config = {}

Config.PLOT_COUNT = 6
Config.BOXES_PER_PLOT = 6
Config.STARTING_COINS = 100
Config.STARTING_SEEDS = 3
Config.SEED_PACK_AMOUNT = 3
Config.SEED_PACK_PRICE = 25
Config.GROW_TIME = 90
Config.HARVEST_REWARD = 45
Config.WEATHER_DURATION = 150

Config.Weather = {
    { Name = "Sunny", Color = Color3.fromRGB(255, 220, 110), Multiplier = 1 },
    { Name = "Rain", Color = Color3.fromRGB(105, 190, 255), Multiplier = 1.15 },
    { Name = "Golden Rain", Color = Color3.fromRGB(255, 190, 65), Multiplier = 1.5 },
    { Name = "Rainbow Shower", Color = Color3.fromRGB(190, 130, 255), Multiplier = 1.3 },
}

return Config
