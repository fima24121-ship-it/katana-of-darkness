local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local DataStoreService = game:GetService("DataStoreService")
local Lighting = game:GetService("Lighting")
local TweenService = game:GetService("TweenService")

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
    local previous = box:FindFirstChild("PlantVisual")
    if previous then previous:Destroy() end
    local plant = Instance.new("Folder")
    plant.Name = "PlantVisual"
    plant.Parent = box

    local elapsed = math.max(0, os.time() - plantedAt)
    local stage = math.clamp(math.floor(elapsed / (Config.GROW_TIME / 3)) + 1, 1, 4)
    local baseY = box.Position.Y + 0.68
    local height = 0.65 + stage * 0.42

    local mound = makePart(plant, "FreshSoil", Vector3.new(1.35, 0.22, 1.35), Vector3.new(box.Position.X, baseY, box.Position.Z), Color3.fromRGB(105, 72, 43), Enum.Material.Ground)
    mound.Shape = Enum.PartType.Ball

    local stemPosition = Vector3.new(box.Position.X, baseY + height / 2, box.Position.Z)
    local stem = makePart(plant, "MainStem", Vector3.new(height, 0.16, 0.16), stemPosition, Color3.fromRGB(55, 155, 65), Enum.Material.Grass)
    stem.Shape = Enum.PartType.Cylinder
    stem.CFrame = CFrame.new(stemPosition) * CFrame.Angles(0, 0, math.rad(90))

    local leafCount = math.min(2 + stage * 2, 8)
    for i = 1, leafCount do
        local side = (i % 2 == 0) and 1 or -1
        local level = math.floor((i - 1) / 2) + 1
        local y = baseY + 0.22 + level * (height / (math.ceil(leafCount / 2) + 1))
        local leaf = makePart(plant, "Leaf_" .. i, Vector3.new(0.22, 0.12, 0.72), Vector3.new(box.Position.X + side * 0.25, y, box.Position.Z), Color3.fromRGB(75 + level * 4, 190 + level * 5, 85), Enum.Material.Grass)
        leaf.Shape = Enum.PartType.Ball
        leaf.CFrame = CFrame.new(leaf.Position) * CFrame.Angles(0, 0, side * math.rad(32))
    end

    if stage >= 3 then
        local bud = makePart(plant, "FlowerBud", Vector3.new(0.38, 0.38, 0.38), Vector3.new(box.Position.X, baseY + height + 0.08, box.Position.Z), Color3.fromRGB(255, 190, 75), Enum.Material.SmoothPlastic)
        bud.Shape = Enum.PartType.Ball
    end

    if stage >= 4 then
        local flowerCenter = Vector3.new(box.Position.X, baseY + height + 0.28, box.Position.Z)
        for petal = 1, 6 do
            local angle = math.rad((petal - 1) * 60)
            local offset = Vector3.new(math.cos(angle) * 0.31, 0, math.sin(angle) * 0.31)
            local bloom = makePart(plant, "Petal_" .. petal, Vector3.new(0.42, 0.2, 0.3), flowerCenter + offset, Color3.fromRGB(255, 105 + petal * 8, 175), Enum.Material.Neon)
            bloom.Shape = Enum.PartType.Ball
        end
        local center = makePart(plant, "FlowerCenter", Vector3.new(0.32, 0.32, 0.32), flowerCenter, Color3.fromRGB(255, 220, 80), Enum.Material.Neon)
        center.Shape = Enum.PartType.Ball
        local light = Instance.new("PointLight")
        light.Color = Color3.fromRGB(255, 150, 210)
        light.Range = 9
        light.Brightness = 0.85
        light.Parent = center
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

local function addLowPolyNature(parent, center, radius, seed)
    local rng = Random.new(seed)
    local greens = {Color3.fromRGB(73,176,88), Color3.fromRGB(92,198,102), Color3.fromRGB(120,211,105), Color3.fromRGB(58,151,83)}
    local flowers = {Color3.fromRGB(255,115,160), Color3.fromRGB(255,220,90), Color3.fromRGB(145,130,255), Color3.fromRGB(255,245,220)}
    for i = 1, 115 do
        local a, d = rng:NextNumber(0, math.pi * 2), rng:NextNumber(12, radius)
        local x, z = center.X + math.cos(a) * d, center.Z + math.sin(a) * d
        local tuft = makePart(parent, "LowPolyGrass_" .. i, Vector3.new(rng:NextNumber(0.35,0.65), rng:NextNumber(0.55,1.05), 0.22), Vector3.new(x,0.55,z), greens[rng:NextInteger(1,#greens)], Enum.Material.Grass)
        tuft.Shape = Enum.PartType.Wedge
        tuft.CFrame = CFrame.new(x,0.55,z) * CFrame.Angles(0,rng:NextNumber(0,math.pi*2),rng:NextNumber(-0.2,0.2))
        if i % 4 == 0 then
            local f = makePart(parent, "TinyFlower_" .. i, Vector3.new(0.22,0.22,0.22), Vector3.new(x,1.05,z), flowers[rng:NextInteger(1,#flowers)], Enum.Material.Neon)
            f.Shape = Enum.PartType.Ball
        end
    end
    for i = 1, 13 do
        local a, d = rng:NextNumber(0, math.pi * 2), rng:NextNumber(radius * 0.48, radius * 0.88)
        local x, z = center.X + math.cos(a) * d, center.Z + math.sin(a) * d
        local h = rng:NextNumber(4.5,6.5)
        local trunk = makePart(parent, "TreeTrunk_" .. i, Vector3.new(1.35,h,1.35), Vector3.new(x,0.5+h/2,z), Color3.fromRGB(123,79,48), Enum.Material.Wood)
        trunk.Shape = Enum.PartType.Cylinder
        for layer = 1, 3 do
            local size = 5.2 - layer * 0.8
            local crown = makePart(parent, "TreeCrown_" .. i .. "_" .. layer, Vector3.new(size,3.2,size), Vector3.new(x,0.5+h+layer*1.15,z), greens[rng:NextInteger(1,#greens)], Enum.Material.Grass)
            crown.Shape = Enum.PartType.Ball
        end
    end
    for i = 1, 28 do
        local a, d = rng:NextNumber(0, math.pi * 2), rng:NextNumber(9, radius * 0.92)
        local x, z = center.X + math.cos(a) * d, center.Z + math.sin(a) * d
        if i % 3 == 0 then
            local rock = makePart(parent, "PastelRock_" .. i, Vector3.new(rng:NextNumber(1.2,2.4),rng:NextNumber(0.8,1.5),rng:NextNumber(1.1,2)), Vector3.new(x,0.85,z), Color3.fromRGB(145,165,185), Enum.Material.Slate)
            rock.Shape = Enum.PartType.Ball
        else
            local bush = makePart(parent, "RoundBush_" .. i, Vector3.new(2.2,1.8,2.2), Vector3.new(x,1.25,z), greens[rng:NextInteger(1,#greens)], Enum.Material.Grass)
            bush.Shape = Enum.PartType.Ball
        end
        if i % 7 == 0 then
            makePart(parent, "MushroomStem_" .. i, Vector3.new(0.28,0.7,0.28), Vector3.new(x+1,1.1,z), Color3.fromRGB(245,230,205), Enum.Material.SmoothPlastic)
            local cap = makePart(parent, "MushroomCap_" .. i, Vector3.new(1.1,0.45,1.1), Vector3.new(x+1,1.55,z), Color3.fromRGB(255,105,120), Enum.Material.SmoothPlastic)
            cap.Shape = Enum.PartType.Ball
        end
    end
end

local function createCloudLayer(parent)
    local cloudFolder = Instance.new("Folder")
    cloudFolder.Name = "SoftMovingClouds"
    cloudFolder.Parent = parent

    local rng = Random.new(8128)
    local cloudWhite = Color3.fromRGB(250, 252, 255)
    local cloudShade = Color3.fromRGB(194, 211, 235)

    for cloudIndex = 1, 12 do
        local cloud = Instance.new("Model")
        cloud.Name = "PuffyCloud_" .. cloudIndex
        cloud.Parent = cloudFolder

        local x = rng:NextNumber(-145, 145)
        local z = rng:NextNumber(-120, 120)
        local y = rng:NextNumber(39, 55)
        local scale = rng:NextNumber(0.85, 1.45)
        local puffCount = rng:NextInteger(6, 9)
        local puffs = {}

        -- Soft blue-grey lower lobes create a gentle shaded underside.
        for puff = 1, puffCount do
            local angle = (puff - 1) / puffCount * math.pi * 2
            local spread = rng:NextNumber(2.1, 3.8) * scale
            local size = rng:NextNumber(5.5, 8.5) * scale
            local offset = Vector3.new(math.cos(angle) * spread, rng:NextNumber(-0.7, 0.1), math.sin(angle) * spread)
            local shadow = makePart(cloud, "SoftShadow_" .. puff, Vector3.new(size * 1.08, size * 0.62, size * 0.92), Vector3.new(x, y - 1.15 * scale, z) + offset, cloudShade, Enum.Material.SmoothPlastic)
            shadow.Shape = Enum.PartType.Ball
            shadow.Transparency = 0.2
            shadow.CanCollide = false
            shadow.CanTouch = false
            shadow.CanQuery = false
            table.insert(puffs, shadow)
        end

        -- Overlapping white spheres make one broad, fluffy cloud silhouette.
        local centerSize = rng:NextNumber(8.5, 11) * scale
        local center = makePart(cloud, "CloudHeart", Vector3.new(centerSize * 1.25, centerSize * 0.78, centerSize), Vector3.new(x, y, z), cloudWhite, Enum.Material.SmoothPlastic)
        center.Shape = Enum.PartType.Ball
        center.CanCollide = false
        center.CanTouch = false
        center.CanQuery = false
        table.insert(puffs, center)

        for puff = 1, puffCount do
            local angle = (puff - 1) / puffCount * math.pi * 2
            local spread = rng:NextNumber(2.2, 4.2) * scale
            local size = rng:NextNumber(5.2, 8.2) * scale
            local offset = Vector3.new(math.cos(angle) * spread, rng:NextNumber(0.25, 1.65) * scale, math.sin(angle) * spread)
            local part = makePart(cloud, "CloudPuff_" .. puff, Vector3.new(size * 1.12, size * 0.82, size), Vector3.new(x, y, z) + offset, cloudWhite:Lerp(Color3.fromRGB(225, 238, 255), rng:NextNumber(0, 0.18)), Enum.Material.SmoothPlastic)
            part.Shape = Enum.PartType.Ball
            part.CanCollide = false
            part.CanTouch = false
            part.CanQuery = false
            table.insert(puffs, part)
        end

        -- Slow drifting with a gentle vertical bob; each cluster keeps its shape.
        local drift = Vector3.new(rng:NextNumber(18, 32), rng:NextNumber(1.2, 2.8), rng:NextNumber(-7, 7))
        local duration = rng:NextNumber(42, 68)
        for partIndex, part in ipairs(puffs) do
            local phase = (partIndex / #puffs) * math.pi
            local goal = {
                Position = part.Position + Vector3.new(drift.X, drift.Y * math.sin(phase), drift.Z)
            }
            local tween = TweenService:Create(part, TweenInfo.new(duration, Enum.EasingStyle.Sine, Enum.EasingDirection.InOut, -1, true), goal)
            tween:Play()
        end
    end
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
    local islandTop = makePart(world, "IslandTopGrass", Vector3.new(184, 0.2, 144), Vector3.new(0, -0.12, 0), Color3.fromRGB(92, 194, 104), Enum.Material.Grass)
    islandTop.CanCollide = true
    makePart(world, "PathEdgeLeft", Vector3.new(1.1, 0.18, 140), Vector3.new(-11.8, 0.38, 0), Color3.fromRGB(255, 226, 160), Enum.Material.Sand)
    makePart(world, "PathEdgeRight", Vector3.new(1.1, 0.18, 140), Vector3.new(11.8, 0.38, 0), Color3.fromRGB(255, 226, 160), Enum.Material.Sand)
    addLowPolyNature(world, Vector3.new(0, 0, 0), 88, 2417)
    createCloudLayer(world)
    for i = 1, 10 do
        local z = -62 + i * 13
        for _, side in ipairs({-1, 1}) do
            local stone = makePart(world, "PathSteppingStone_" .. i .. "_" .. side, Vector3.new(3.2, 0.35, 4.2), Vector3.new(side * 14, 0.45, z), Color3.fromRGB(225, 205, 170), Enum.Material.Slate)
            stone.CFrame *= CFrame.Angles(0, math.rad((i % 3 - 1) * 8), 0)
        end
    end

    plotsFolder = Instance.new("Folder")
    plotsFolder.Name = "Garages"
    plotsFolder.Parent = world

    for plotIndex = 1, Config.PLOT_COUNT do
        local plot = Instance.new("Model")
        plot.Name = "Garage_" .. plotIndex
        plot.Parent = plotsFolder
        local x = ((plotIndex - 1) % 3 - 1) * 58
        local z = (math.floor((plotIndex - 1) / 3) - 0.5) * 62

        -- Bright garage shell with a large open front
        makePart(plot, "Floor", Vector3.new(42, 1, 34), Vector3.new(x, 0.5, z), Color3.fromRGB(215, 225, 235), Enum.Material.Concrete)
        makePart(plot, "BackWall", Vector3.new(42, 13, 1), Vector3.new(x, 7, z - 17), Color3.fromRGB(85, 145, 225), Enum.Material.SmoothPlastic)
        makePart(plot, "LeftWall", Vector3.new(1, 13, 34), Vector3.new(x - 21, 7, z), Color3.fromRGB(110, 180, 245), Enum.Material.SmoothPlastic)
        makePart(plot, "RightWall", Vector3.new(1, 13, 34), Vector3.new(x + 21, 7, z), Color3.fromRGB(110, 180, 245), Enum.Material.SmoothPlastic)
        makePart(plot, "Roof", Vector3.new(42, 1, 34), Vector3.new(x, 13.5, z), Color3.fromRGB(55, 95, 165), Enum.Material.SmoothPlastic)

        -- Colored structural trims and a readable garage entrance
        for _, side in ipairs({-1, 1}) do
            makePart(plot, "FrontPillar", Vector3.new(1.5, 13, 1.5), Vector3.new(x + side * 19.5, 7, z + 16), Color3.fromRGB(255, 190, 75), Enum.Material.SmoothPlastic)
            makePart(plot, "WallTrim", Vector3.new(0.25, 13, 0.35), Vector3.new(x + side * 20.25, 7, z), Color3.fromRGB(65, 105, 180), Enum.Material.Neon)
        end
        makePart(plot, "EntranceHeader", Vector3.new(40, 1.2, 1.5), Vector3.new(x, 13, z + 16), Color3.fromRGB(255, 190, 75), Enum.Material.SmoothPlastic)
        makePart(plot, "RoofGlow", Vector3.new(38, 0.18, 0.25), Vector3.new(x, 12.85, z + 15.1), Color3.fromRGB(100, 235, 255), Enum.Material.Neon)

        -- Back-wall windows, wall panels and a colorful floor grid
        for window = 1, 3 do
            local wx = x + (window - 2) * 12
            local glass = makePart(plot, "Window_" .. window, Vector3.new(8, 4.5, 0.18), Vector3.new(wx, 8.3, z - 16.35), Color3.fromRGB(115, 225, 255), Enum.Material.Glass)
            glass.Transparency = 0.25
            makePart(plot, "WindowFrameTop_" .. window, Vector3.new(8.5, 0.25, 0.35), Vector3.new(wx, 10.65, z - 16.2), Color3.fromRGB(245, 250, 255), Enum.Material.SmoothPlastic)
            makePart(plot, "WindowFrameBottom_" .. window, Vector3.new(8.5, 0.25, 0.35), Vector3.new(wx, 5.95, z - 16.2), Color3.fromRGB(245, 250, 255), Enum.Material.SmoothPlastic)
        end
        for tile = 1, 5 do
            makePart(plot, "FloorStripe_" .. tile, Vector3.new(0.12, 0.04, 30), Vector3.new(x - 18 + tile * 6, 1.03, z), Color3.fromRGB(120, 190, 225), Enum.Material.Neon)
        end

        -- Ceiling lamps
        for lamp = 1, 3 do
            local lx = x + (lamp - 2) * 12
            local fixture = makePart(plot, "CeilingLamp_" .. lamp, Vector3.new(5, 0.25, 1.2), Vector3.new(lx, 12.85, z), Color3.fromRGB(255, 245, 190), Enum.Material.Neon)
            local point = Instance.new("PointLight")
            point.Color = Color3.fromRGB(255, 235, 190)
            point.Range = 18
            point.Brightness = 0.65
            point.Parent = fixture
        end

        local sign = makePart(plot, "Sign", Vector3.new(13, 3.2, 0.6), Vector3.new(x, 9.5, z + 17.1), Color3.fromRGB(255, 215, 85), Enum.Material.Neon)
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

            -- Open cardboard planter: low base, four raised sides and folded corner tabs
            local box = makePart(plot, "SoilBox_" .. boxIndex, Vector3.new(7, 0.65, 7), Vector3.new(bx, 1.35, bz), Color3.fromRGB(190, 132, 78), Enum.Material.WoodPlanks)
            makePart(plot, "CardboardFront_" .. boxIndex, Vector3.new(7, 1.15, 0.28), Vector3.new(bx, 2.05, bz + 3.35), Color3.fromRGB(205, 151, 92), Enum.Material.Cardboard)
            makePart(plot, "CardboardBack_" .. boxIndex, Vector3.new(7, 1.15, 0.28), Vector3.new(bx, 2.05, bz - 3.35), Color3.fromRGB(180, 126, 75), Enum.Material.Cardboard)
            makePart(plot, "CardboardLeft_" .. boxIndex, Vector3.new(0.28, 1.15, 6.7), Vector3.new(bx - 3.35, 2.05, bz), Color3.fromRGB(195, 139, 82), Enum.Material.Cardboard)
            makePart(plot, "CardboardRight_" .. boxIndex, Vector3.new(0.28, 1.15, 6.7), Vector3.new(bx + 3.35, 2.05, bz), Color3.fromRGB(195, 139, 82), Enum.Material.Cardboard)
            makePart(plot, "Soil_" .. boxIndex, Vector3.new(6.25, 0.22, 6.25), Vector3.new(bx, 1.83, bz), Color3.fromRGB(75, 48, 30), Enum.Material.Ground)
            makePart(plot, "CardboardLabel_" .. boxIndex, Vector3.new(1.4, 0.65, 0.08), Vector3.new(bx, 2.05, bz + 3.51), Color3.fromRGB(245, 220, 165), Enum.Material.SmoothPlastic)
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
