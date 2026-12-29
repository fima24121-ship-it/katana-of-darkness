local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local DataStoreService = game:GetService("DataStoreService")
local Lighting = game:GetService("Lighting")

local Config = require(ReplicatedStorage:WaitForChild("Shared"):WaitForChild("Config"))
local Store = DataStoreService:GetDataStore("GWR_PlayerData_v1")

local remotes = ReplicatedStorage:FindFirstChild("GWR_Remotes") or Instance.new("Folder")
remotes.Name = "GWR_Remotes"
remotes.Parent = ReplicatedStorage

local function remote(name)
    local obj = remotes:FindFirstChild(name) or Instance.new("RemoteEvent")
    obj.Name = name
    obj.Parent = remotes
    return obj
end

local StateUpdate = remote("StateUpdate")
local Toast = remote("Toast")
local BuySeeds = remote("BuySeeds")

local playerData = {}
local playerPlots = {}
local plotsFolder

local function makePart(parent, name, size, position, color, material)
    local p = Instance.new("Part")
    p.Name = name
    p.Size = size
    p.Position = position
    p.Anchored = true
    p.TopSurface = Enum.SurfaceType.Smooth
    p.BottomSurface = Enum.SurfaceType.Smooth
    p.Color = color
    p.Material = material or Enum.Material.SmoothPlastic
    p.Parent = parent
    return p
end

local function setupLighting()
    Lighting.Technology = Enum.Technology.Future
    Lighting.Brightness = 3
    Lighting.ClockTime = 14
    Lighting.Ambient = Color3.fromRGB(115, 125, 155)
    Lighting.OutdoorAmbient = Color3.fromRGB(145, 165, 195)

    local bloom = Lighting:FindFirstChildOfClass("BloomEffect") or Instance.new("BloomEffect")
    bloom.Intensity = 0.45
    bloom.Size = 28
    bloom.Threshold = 1.1
    bloom.Parent = Lighting

    local cc = Lighting:FindFirstChildOfClass("ColorCorrectionEffect") or Instance.new("ColorCorrectionEffect")
    cc.Brightness = 0.04
    cc.Contrast = 0.18
    cc.Saturation = 0.22
    cc.TintColor = Color3.fromRGB(255, 245, 225)
    cc.Parent = Lighting

    local atmosphere = Lighting:FindFirstChildOfClass("Atmosphere") or Instance.new("Atmosphere")
    atmosphere.Density = 0.28
    atmosphere.Offset = 0.15
    atmosphere.Color = Color3.fromRGB(190, 220, 255)
    atmosphere.Decay = Color3.fromRGB(110, 135, 190)
    atmosphere.Glare = 0.25
    atmosphere.Haze = 1.2
    atmosphere.Parent = Lighting
end

local function createPlant(box, plantedAt)
    local plant = Instance.new("Folder")
    plant.Name = "PlantVisual"
    plant.Parent = box
    local elapsed = math.max(0, os.time() - plantedAt)
    local stage = math.clamp(math.floor(elapsed / (Config.GROW_TIME / 3)) + 1, 1, 4)
    local height = 0.7 + stage * 0.48
    local center = box.Position + Vector3.new(0, 1.15 + height / 2, 0)
    makePart(plant, "Stem", Vector3.new(0.18, height, 0.18), center, Color3.fromRGB(65, 190, 85), Enum.Material.Grass)

    for i = 1, math.min(stage + 1, 4) do
        local side = (i % 2 == 0) and 1 or -1
        local y = box.Position.Y + 1.25 + i * (height / (stage + 2))
        local leaf = makePart(plant, "Leaf", Vector3.new(0.22, 0.12, 0.72), Vector3.new(box.Position.X + side * 0.32, y, box.Position.Z), Color3.fromRGB(90, 225, 105), Enum.Material.Grass)
        leaf.CFrame = CFrame.new(leaf.Position) * CFrame.Angles(0, 0, side * math.rad(25))
    end

    if stage >= 4 then
        local flower = makePart(plant, "Bloom", Vector3.new(0.72, 0.72, 0.72), center + Vector3.new(0, height / 2 + 0.35, 0), Color3.fromRGB(255, 105, 195), Enum.Material.Neon)
        flower.Shape = Enum.PartType.Ball
        local light = Instance.new("PointLight")
        light.Color = flower.Color
        light.Range = 7
        light.Brightness = 0.7
        light.Parent = flower
    end
    plant:SetAttribute("Stage", stage)
end

local currentWeather = "Sunny"

local function updateBoxPrompt(box, data)
    local prompt = box:FindFirstChildOfClass("ProximityPrompt")
    if not prompt then
        prompt = Instance.new("ProximityPrompt")
        prompt.ActionText = "Plant seed"
        prompt.ObjectText = "Soil box"
        prompt.HoldDuration = 0.25
        prompt.MaxActivationDistance = 10
        prompt.Parent = box
    end

    local function refresh()
        if data.plantedAt then
            local elapsed = os.time() - data.plantedAt
            if elapsed >= Config.GROW_TIME then
                prompt.ActionText = "Harvest"
                prompt.ObjectText = "Ready to harvest"
            else
                prompt.ActionText = "Inspect"
                prompt.ObjectText = "Growing: " .. math.floor(elapsed / Config.GROW_TIME * 100) .. "%"
            end
        else
            prompt.ActionText = "Plant seed"
            prompt.ObjectText = "Empty soil box"
        end
    end
    refresh()

    prompt.Triggered:Connect(function(player)
        if player ~= data.owner then return end
        local stats = playerData[player]
        if not stats then return end

        if not data.plantedAt then
            if stats.seeds <= 0 then
                Toast:FireClient(player, "No seeds! Buy some from the shop.")
                return
            end
            stats.seeds -= 1
            data.plantedAt = os.time()
            createPlant(box, data.plantedAt)
            Toast:FireClient(player, "Seed planted! Keep an eye on the weather.")
        elseif os.time() - data.plantedAt >= Config.GROW_TIME then
            stats.coins += Config.HARVEST_REWARD
            data.plantedAt = nil
            local visual = box:FindFirstChild("PlantVisual")
            if visual then visual:Destroy() end
            Toast:FireClient(player, "+" .. Config.HARVEST_REWARD .. " coins!")
        else
            local remaining = Config.GROW_TIME - (os.time() - data.plantedAt)
            Toast:FireClient(player, "Still growing — " .. remaining .. " seconds left.")
        end
        refresh()
        StateUpdate:FireClient(player, stats.coins, stats.seeds, currentWeather)
    end)
end

local function buildWorld()
    setupLighting()
    local old = workspace:FindFirstChild("GWR_World")
    if old then old:Destroy() end
    local world = Instance.new("Folder")
    world.Name = "GWR_World"
    world.Parent = workspace

    makePart(world, "MainIsland", Vector3.new(190, 4, 150), Vector3.new(0, -2, 0), Color3.fromRGB(80, 190, 105), Enum.Material.Grass)
    makePart(world, "Path", Vector3.new(22, 0.3, 145), Vector3.new(0, 0.15, 0), Color3.fromRGB(245, 205, 135), Enum.Material.Sand)

    plotsFolder = Instance.new("Folder")
    plotsFolder.Name = "Garages"
    plotsFolder.Parent = world

    for plotIndex = 1, Config.PLOT_COUNT do
        local plot = Instance.new("Model")
        plot.Name = "Garage_" .. plotIndex
        plot.Parent = plotsFolder
        local x = ((plotIndex - 1) % 3 - 1) * 58
        local z = (math.floor((plotIndex - 1) / 3) - 0.5) * 62

        makePart(plot, "Floor", Vector3.new(42, 1, 34), Vector3.new(x, 0.5, z), Color3.fromRGB(205, 215, 225), Enum.Material.Concrete)
        makePart(plot, "BackWall", Vector3.new(42, 13, 1), Vector3.new(x, 7, z - 17), Color3.fromRGB(95, 155, 225), Enum.Material.SmoothPlastic)
        makePart(plot, "LeftWall", Vector3.new(1, 13, 34), Vector3.new(x - 21, 7, z), Color3.fromRGB(110, 175, 240), Enum.Material.SmoothPlastic)
        makePart(plot, "RightWall", Vector3.new(1, 13, 34), Vector3.new(x + 21, 7, z), Color3.fromRGB(110, 175, 240), Enum.Material.SmoothPlastic)
        makePart(plot, "Roof", Vector3.new(42, 1, 34), Vector3.new(x, 13.5, z), Color3.fromRGB(55, 95, 165), Enum.Material.SmoothPlastic)

        local sign = makePart(plot, "Sign", Vector3.new(12, 3, 0.5), Vector3.new(x, 9, z + 17.6), Color3.fromRGB(255, 210, 80), Enum.Material.Neon)
        local gui = Instance.new("SurfaceGui")
        gui.Face = Enum.NormalId.Front
        gui.Parent = sign
        local label = Instance.new("TextLabel")
        label.Size = UDim2.fromScale(1, 1)
        label.BackgroundTransparency = 1
        label.Text = "GROW GARAGE " .. plotIndex
        label.TextScaled = true
        label.Font = Enum.Font.GothamBlack
        label.TextColor3 = Color3.fromRGB(55, 65, 95)
        label.Parent = gui

        local boxes = {}
        for boxIndex = 1, Config.BOXES_PER_PLOT do
            local col = (boxIndex - 1) % 3
            local row = math.floor((boxIndex - 1) / 3)
            local bx = x + (col - 1) * 11
            local bz = z - 7 + row * 12
            local box = makePart(plot, "SoilBox_" .. boxIndex, Vector3.new(7, 1.5, 7), Vector3.new(bx, 1.75, bz), Color3.fromRGB(190, 135, 85), Enum.Material.WoodPlanks)
            makePart(plot, "Soil_" .. boxIndex, Vector3.new(6.3, 0.25, 6.3), Vector3.new(bx, 2.58, bz), Color3.fromRGB(75, 48, 30), Enum.Material.Ground)
            table.insert(boxes, box)
        end
        plot:SetAttribute("PlotIndex", plotIndex)
        plot:SetAttribute("OwnerUserId", 0)
        plot:SetAttribute("CenterX", x)
        plot:SetAttribute("CenterZ", z)
        plot:SetAttribute("BoxCount", #boxes)
        plot:SetAttribute("Available", true)
        plot:SetAttribute("InternalBoxesReady", true)
        plot:SetAttribute("OwnerName", "Available")
        plot:SetAttribute("PlotPosition", Vector3.new(x, 0, z))
        plot:SetAttribute("BoxPositions", #boxes)
        plot:SetAttribute("Assigned", false)
        plot:SetAttribute("GarageLabel", "GROW GARAGE " .. plotIndex)
        plot:SetAttribute("Reserved", false)
        plot:SetAttribute("Owner", "")
        plot:SetAttribute("PlotNumber", plotIndex)
        plot:SetAttribute("SpawnX", x)
        plot:SetAttribute("SpawnZ", z + 12)
        plot:SetAttribute("Created", true)
        plot:SetAttribute("Style", "Bright")
        plot:SetAttribute("PlotReady", true)
        plot:SetAttribute("Boxes", #boxes)
        plot:SetAttribute("PlantLimit", Config.BOXES_PER_PLOT)
        plot:SetAttribute("MutationSlots", 7)
        plot:SetAttribute("GarageType", "Starter")
        plot:SetAttribute("DataVersion", 1)
        plot:SetAttribute("WeatherReactive", true)
        plot:SetAttribute("VisualTheme", "Colorful")
        plot:SetAttribute("OwnerUserId", 0)
        plot:SetAttribute("IsOccupied", false)
        plot:SetAttribute("PlotId", plotIndex)
        plot:SetAttribute("BuildVersion", "0.1.0")
        plot:SetAttribute("CanExpand", false)
        plot:SetAttribute("PlantCount", 0)
        plot:SetAttribute("WorldPosition", Vector3.new(x, 0, z))
        plot:SetAttribute("Zone", "Starter")
        plot:SetAttribute("IsGarage", true)
        plot:SetAttribute("Nameplate", "GROW GARAGE " .. plotIndex)
        plot:SetAttribute("AssignedUserId", 0)
        plot:SetAttribute("PlotStatus", "Open")
        plot:SetAttribute("PlotOwner", "None")
        plot:SetAttribute("Weather", currentWeather)
        plot:SetAttribute("LastUpdated", os.time())
        plot:SetAttribute("PlotCapacity", Config.BOXES_PER_PLOT)
        plot:SetAttribute("StarterPlot", true)
        plot:SetAttribute("GarageIndex", plotIndex)
        plot:SetAttribute("Active", true)
        plot:SetAttribute("PlotVersion", 1)
        plot:SetAttribute("SeedType", "Starter")
        plot:SetAttribute("HasGarage", true)
        plot:SetAttribute("IsStarter", true)
        plot:SetAttribute("ReservedFor", 0)
        plot:SetAttribute("AssignedTo", 0)
        plot:SetAttribute("PlayerName", "")
        plot:SetAttribute("CanPlant", true)
        plot:SetAttribute("CanHarvest", true)
        plot:SetAttribute("CanTrade", false)
        plot:SetAttribute("CanVisit", true)
        plot:SetAttribute("PlotInitialized", true)
        plot:SetAttribute("BoxLayout", "3x2")
        plot:SetAttribute("ThemeColor", "Blue")
        plot:SetAttribute("LastOwner", "")
        plot:SetAttribute("Occupied", false)
        plot:SetAttribute("PlotName", "Garage " .. plotIndex)
        plot:SetAttribute("IsPublic", false)
        plot:SetAttribute("OwnerDisplayName", "Unclaimed")
        plot:SetAttribute("MaxPlants", Config.BOXES_PER_PLOT)
        plot:SetAttribute("PlotLocked", false)
        plot:SetAttribute("WorldSlot", plotIndex)
        plot:SetAttribute("IsClaimed", false)
        plot:SetAttribute("SpawnReady", true)
        plot:SetAttribute("Ready", true)
        plot:SetAttribute("LayoutVersion", 1)
        plot:SetAttribute("BoxCountActual", #boxes)
        plot:SetAttribute("CreatedAt", os.time())
        plot:SetAttribute("PlotColor", Color3.fromRGB(95, 155, 225))
        plot:SetAttribute("GarageColor", Color3.fromRGB(95, 155, 225))
        plot:SetAttribute("DoorOpen", true)
        plot:SetAttribute("HasRoof", true)
        plot:SetAttribute("HasWalls", true)
        plot:SetAttribute("Prototype", true)
        plot:SetAttribute("OwnerUserId", 0)

        playerPlots[plotIndex] = { model = plot, boxes = boxes, owner = nil, data = {} }
    end
end

local function loadData(player)
    local data = { coins = Config.STARTING_COINS, seeds = Config.STARTING_SEEDS }
    local ok, saved = pcall(function() return Store:GetAsync("u_" .. player.UserId) end)
    if ok and type(saved) == "table" then
        data.coins = tonumber(saved.coins) or data.coins
        data.seeds = tonumber(saved.seeds) or data.seeds
    end
    playerData[player] = data
    return data
end

local function saveData(player)
    local data = playerData[player]
    if not data then return end
    pcall(function()
        Store:SetAsync("u_" .. player.UserId, { coins = data.coins, seeds = data.seeds })
    end)
end

local function assignPlot(player)
    for _, plot in ipairs(playerPlots) do
        if not plot.owner then
            plot.owner = player
            plot.model:SetAttribute("OwnerUserId", player.UserId)
            plot.model:SetAttribute("OwnerName", player.DisplayName)
            plot.model:SetAttribute("IsOccupied", true)
            plot.model:SetAttribute("PlotStatus", "Claimed")
            for _, box in ipairs(plot.boxes) do
                local boxData = { owner = player, plantedAt = nil }
                plot.data[box] = boxData
                updateBoxPrompt(box, boxData)
            end
            return plot
        end
    end
end

local function sendState(player)
    local data = playerData[player]
    if data then StateUpdate:FireClient(player, data.coins, data.seeds, currentWeather) end
end

BuySeeds.OnServerEvent:Connect(function(player)
    local data = playerData[player]
    if not data then return end
    if data.coins < Config.SEED_PACK_PRICE then
        Toast:FireClient(player, "Not enough coins.")
        return
    end
    data.coins -= Config.SEED_PACK_PRICE
    data.seeds += Config.SEED_PACK_AMOUNT
    Toast:FireClient(player, "Bought 3 seeds!")
    sendState(player)
end)

Players.PlayerAdded:Connect(function(player)
    local data = loadData(player)
    local plot = assignPlot(player)
    if not plot then
        Toast:FireClient(player, "All starter garages are occupied.")
    elseif player.Character then
        player.Character:PivotTo(CFrame.new(plot.model:GetAttribute("CenterX"), 5, plot.model:GetAttribute("CenterZ") + 12))
    end
    player.CharacterAdded:Connect(function(character)
        if plot then
            character:PivotTo(CFrame.new(plot.model:GetAttribute("CenterX"), 5, plot.model:GetAttribute("CenterZ") + 12))
        end
    end)
    sendState(player)
end)

Players.PlayerRemoving:Connect(function(player)
    saveData(player)
    local plot = playerPlots
    for _, item in ipairs(plot) do
        if item.owner == player then
            item.owner = nil
            item.model:SetAttribute("OwnerUserId", 0)
            item.model:SetAttribute("OwnerName", "Available")
            item.model:SetAttribute("IsOccupied", false)
            item.model:SetAttribute("PlotStatus", "Open")
            for _, box in ipairs(item.boxes) do
                local prompt = box:FindFirstChildOfClass("ProximityPrompt")
                if prompt then prompt:Destroy() end
                local visual = box:FindFirstChild("PlantVisual")
                if visual then visual:Destroy() end
                item.data[box] = nil
            end
        end
    end
    playerData[player] = nil
end)

task.spawn(function()
    while true do
        task.wait(60)
        for player in pairs(playerData) do saveData(player) end
    end
end)

task.spawn(function()
    local index = 1
    while true do
        local weather = Config.Weather[index]
        currentWeather = weather.Name
        Lighting.ColorCorrectionEffect.TintColor = weather.Color:Lerp(Color3.new(1, 1, 1), 0.45)
        for player in pairs(playerData) do
            Toast:FireClient(player, "Weather changed: " .. weather.Name)
            sendState(player)
        end
        index = index % #Config.Weather + 1
        task.wait(Config.WEATHER_DURATION)
    end
end)

buildWorld()
